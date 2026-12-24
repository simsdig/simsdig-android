package com.android.feature.lms.ui.quizattempt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.android.core.assessment.integrity.AppLeaveReportGate
import com.android.core.assessment.integrity.BackOutCost
import com.android.core.assessment.integrity.LeaveReporter
import com.android.core.common.Resource
import com.android.core.common.time.ServerClock
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.FAR_FUTURE
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.appSwitchResult
import com.android.feature.lms.data.repository.LmsErrors
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.ReportQuizAppSwitchUseCase
import com.android.feature.lms.domain.usecase.ReportQuizLocationUseCase
import com.android.feature.lms.domain.usecase.SaveQuizAnswersUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SubmitQuizAttemptUseCase
import com.android.feature.lms.essayQuestion
import com.android.feature.lms.quizAttemptDetail
import com.android.feature.lms.quizRef
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import com.android.feature.lms.tickingViewModelTest
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * A strict quiz while it is being taken (SG-253): every leave of the app is reported once, the
 * warning says how many chances are left, and the lock stops the clock and the autosave.
 *
 * The leave gate runs on a clock this test owns, so "the same leave dispatched twice" and "a second
 * leave" are told apart by moving [now], never by sleeping.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizAttemptIntegrityTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()
    private val built = mutableListOf<ViewModel>()
    private var now = 10_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- when a leave is reported ----

    @Test
    fun `one leave is reported once, however many stops it dispatches`() = quizTest {
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(1, reports())
    }

    @Test
    fun `coming back and leaving again is a second leave`() = quizTest {
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        now += 2_000
        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(2, reports())
    }

    /** A stop, start, stop flicker inside the window is one leave dispatched twice, not two. */
    @Test
    fun `a return and leave inside the coalescing window is not a second leave`() = quizTest {
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        now += 500
        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(1, reports())
    }

    @Test
    fun `a loose quiz never reports a leave`() = quizTest {
        val vm = startedWith(quizAttemptDetail(quiz = quizRef(dueAt = FAR_FUTURE)))

        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(0, reports())
    }

    @Test
    fun `a finished attempt never reports a leave`() = quizTest {
        val vm = startedWith(strictAttempt(status = QuizAttemptStatus.SUBMITTED))

        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(0, reports())
    }

    // ---- backing out (SG-273) ----

    /** The pop that follows stops the screen's lifecycle too; that is the same leave, not a second. */
    @Test
    fun `backing out of a strict attempt is one leave, reported before the screen goes`() = quizTest {
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.leave()
        assertTrue(vm.uiState.value.isLeaving)
        assertTrue("nothing leaves before the report is in", effects.isEmpty())
        runCurrent()
        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(1, reports())
        assertEquals(listOf<QuizAttemptEffect>(QuizAttemptEffect.Leave), effects)
        assertTrue("the dialog stays up until the screen is gone", vm.uiState.value.isLeaving)
        assertEquals(1, vm.uiState.value.appSwitchCount)
        assertEquals(
            "the dialog keeps the cost that was confirmed",
            BackOutCost.Counted(warningsLeft = 2),
            vm.uiState.value.leaveDialogCost,
        )
    }

    @Test
    fun `backing out of a loose quiz leaves without a report`() = quizTest {
        val vm = startedWith(quizAttemptDetail(quiz = quizRef(dueAt = FAR_FUTURE)))
        val effects = record(vm.effect)

        vm.leave()
        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(0, reports())
        assertEquals(listOf<QuizAttemptEffect>(QuizAttemptEffect.Leave), effects)
    }

    @Test
    fun `backing out of a finished attempt leaves without a report`() = quizTest {
        val vm = startedWith(strictAttempt(status = QuizAttemptStatus.SUBMITTED))
        val effects = record(vm.effect)

        vm.leave()
        runCurrent()

        assertEquals(0, reports())
        assertEquals(listOf<QuizAttemptEffect>(QuizAttemptEffect.Leave), effects)
    }

    /** The lock notice on the same screen tells the student why, as a lock from leaving the app does. */
    @Test
    fun `a back-out that reaches the limit locks the attempt and stays to show it`() = quizTest {
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = startedWith(strictAttempt(appSwitchCount = 2))
        val effects = record(vm.effect)

        vm.leave()
        runCurrent()

        assertTrue(effects.isEmpty())
        assertEquals(QuizAttemptStatus.LOCKED, vm.uiState.value.status)
        assertEquals(3, vm.uiState.value.appSwitchCount)
        assertNull(vm.uiState.value.remainingSeconds)
        assertFalse(vm.uiState.value.isLeaving)
    }

    /** Otherwise airplane mode, a back-out and the browser would be a free look-up. */
    @Test
    fun `an offline back-out stays on the attempt`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.leave()
        runCurrent()

        assertEquals(
            listOf<QuizAttemptEffect>(
                QuizAttemptEffect.ShowLeaveFailed("Gagal keluar dari kuis. Periksa koneksi internet lalu coba lagi."),
            ),
            effects,
        )
        assertEquals(QuizAttemptStatus.IN_PROGRESS, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isLeaving)
    }

    /** A closed attempt or a dead session would otherwise keep the student here for good. */
    @Test
    fun `a back-out the server refuses still leaves`() = quizTest {
        repository.appSwitchAnswer = {
            Resource.Error("Percobaan sudah dikumpulkan (quiz/app-switch E-370014 400)", isRefused = true)
        }
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.leave()
        runCurrent()

        assertEquals(listOf<QuizAttemptEffect>(QuizAttemptEffect.Leave), effects)
    }

    /** A 5xx, a captive portal's page or a blocked endpoint is no more a way out than airplane mode. */
    @Test
    fun `a back-out the server fails to answer stays on the attempt`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Terjadi kesalahan: 503") }
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.leave()
        runCurrent()

        assertEquals(
            "the student's line is not blamed for Core's failure",
            listOf<QuizAttemptEffect>(QuizAttemptEffect.ShowLeaveFailed("Gagal keluar dari kuis karena belum tercatat. Coba lagi sebentar lagi.")),
            effects,
        )
        assertFalse(vm.uiState.value.isLeaving)
    }

    @Test
    fun `an offline back-out in the foreground asks for pinning again`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = startedWith(strictAttempt())

        vm.leave()
        runCurrent()

        assertEquals(1, vm.uiState.value.lockTaskRequest)
    }

    @Test
    fun `a leave of the app during an offline back-out is reported once the back-out fails`() = quizTest {
        var sent = 0
        repository.appSwitchAnswer = {
            if (++sent == 1) {
                Resource.Error("Masalah koneksi internet", isOffline = true)
            } else {
                Resource.Success(appSwitchResult())
            }
        }
        repository.writeGate = CompletableDeferred()
        val vm = startedWith(strictAttempt())

        vm.leave()
        runCurrent()
        vm.onAppBackgrounded()
        runCurrent()
        assertEquals("one report in flight", 1, reports())

        repository.writeGate?.complete(Unit)
        runCurrent()

        assertEquals(2, reports())
        assertEquals(1, vm.uiState.value.appSwitchCount)
    }

    /** The leave held during the back-out passed the gate then, so a repeated stop of it is still one leave. */
    @Test
    fun `a leave held during a back-out is reported once, however many stops it dispatches`() = quizTest {
        var sent = 0
        repository.appSwitchAnswer = {
            if (++sent == 1) {
                Resource.Error("Masalah koneksi internet", isOffline = true)
            } else {
                Resource.Success(appSwitchResult())
            }
        }
        repository.writeGate = CompletableDeferred()
        val vm = startedWith(strictAttempt())

        vm.leave()
        runCurrent()
        vm.onAppBackgrounded()
        repository.writeGate?.complete(Unit)
        runCurrent()
        now += 2_000
        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(2, reports())
    }

    /** A submit in the meantime ends the attempt, so the held leave goes with it and is not sent later. */
    @Test
    fun `a leave held during a back-out does not outlive a submit`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        repository.writeGate = CompletableDeferred()
        repository.submitQuizAnswer = { Resource.Error("Gagal mengumpulkan") }
        val vm = startedWith(strictAttempt())

        vm.leave()
        runCurrent()
        vm.onAppBackgrounded()
        repository.inFlight = CompletableDeferred()
        vm.submit()
        runCurrent()
        repository.writeGate?.complete(Unit)
        runCurrent()
        assertEquals(1, reports())

        repository.inFlight?.complete(Unit)
        runCurrent()
        vm.onAppForegrounded()
        vm.leave()
        runCurrent()

        assertEquals("only the two back-outs", 2, reports())
    }

    /** The student came back, confirmed Keluar, then left again before the leave before it settled. */
    @Test
    fun `a leave of the app while a back-out waits is held for it`() = quizTest {
        var sent = 0
        repository.appSwitchAnswer = {
            when (++sent) {
                1 -> Resource.Success(uncounted())
                2 -> Resource.Error("Masalah koneksi internet", isOffline = true)
                else -> Resource.Success(appSwitchResult())
            }
        }
        repository.writeGate = CompletableDeferred()
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        vm.leave()
        now += 2_000
        vm.onAppBackgrounded()
        repository.writeGate?.complete(Unit)
        runCurrent()

        assertEquals("the leave, the failed back-out, then the leave held for it", 3, reports())
    }

    @Test
    fun `a failed back-out leaves the app watched as before`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = startedWith(strictAttempt())
        vm.leave()
        runCurrent()

        repository.appSwitchAnswer = { Resource.Success(appSwitchResult()) }
        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(2, reports())
    }

    @Test
    fun `a second tap while the back-out is being reported sends nothing more`() = quizTest {
        repository.writeGate = CompletableDeferred()
        val vm = startedWith(strictAttempt())

        vm.leave()
        runCurrent()
        vm.leave()
        runCurrent()

        assertEquals(1, reports())
    }

    /** The student came back and backed out: a second departure, reported once the first settles. */
    @Test
    fun `a back-out confirmed while a leave is being reported waits for it`() = quizTest {
        repository.writeGate = CompletableDeferred()
        repository.appSwitchAnswer = { Resource.Success(uncounted()) }
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        vm.leave()
        runCurrent()
        assertTrue("the dialog shows it is working", vm.uiState.value.isLeaving)
        assertEquals(1, reports())

        repository.writeGate?.complete(Unit)
        runCurrent()

        assertEquals(2, reports())
        assertEquals(QuizAttemptEffect.Leave, effects.last())
        assertEquals("no pin prompt over a screen that is going", 0, vm.uiState.value.lockTaskRequest)
    }

    /** The dialog priced the back-out before that leave counted: the new price needs the student's word. */
    @Test
    fun `a waiting back-out asks again when the leave before it changed its cost`() = quizTest {
        repository.writeGate = CompletableDeferred()
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        vm.leave()
        repository.writeGate?.complete(Unit)
        runCurrent()

        assertEquals("only the leave", 1, reports())
        assertEquals(QuizAttemptEffect.NavigateBack, effects.last())
        assertFalse(vm.uiState.value.isLeaving)
        assertEquals(BackOutCost.Counted(warningsLeft = 1), vm.uiState.value.leaveDialogCost)
    }

    /** Core counts a reportId once (SG-307), so a back-out whose reply was lost is not counted twice. */
    @Test
    fun `a retried back-out resends its report, after the unsent leave of the app between`() =
        quizTest {
            repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
            val vm = startedWith(strictAttempt())

            vm.leave()
            runCurrent()
            vm.onAppBackgrounded()
            runCurrent()
            vm.onAppForegrounded()
            vm.leave()
            runCurrent()

            val (backOut, leave, resentLeave, retry) = repository.appSwitchReportIds
            assertEquals(backOut, retry)
            assertEquals(leave, resentLeave)
            assertTrue(leave != backOut)
        }

    @Test
    fun `a leave still unsent on return goes out once an autosave gets through`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        runCurrent()
        assertEquals(2, repository.appSwitchReportIds.size)

        repository.appSwitchAnswer = { Resource.Success(appSwitchResult()) }
        vm.onAnswerChange("question-1", AnswerResponse.Essay("jawaban"))
        advanceTimeBy(2_000)
        runCurrent()

        assertEquals(3, repository.appSwitchReportIds.size)
        assertEquals(1, repository.appSwitchReportIds.distinct().size)
        assertEquals(1, vm.uiState.value.appSwitchCount)
    }

    /** Nothing else carries it when the student answers nothing more (SG-480). */
    @Test
    fun `a leave still unsent on return goes out on the resend tick without an autosave`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        runCurrent()
        assertEquals(2, repository.appSwitchReportIds.size)

        repository.appSwitchAnswer = { Resource.Success(appSwitchResult()) }
        advanceTimeBy(LeaveReporter.RESEND_INTERVAL_MS)
        runCurrent()

        assertEquals(3, repository.appSwitchReportIds.size)
        assertEquals(1, repository.appSwitchReportIds.distinct().size)
        assertEquals(1, vm.uiState.value.appSwitchCount)
        assertTrue(repository.calls.none { it.startsWith("saveQuizAnswers") })
    }

    @Test
    fun `a leave still unsent goes out after a reload that outlasted a resend tick`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = startedWith(strictAttempt())
        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        runCurrent()

        repository.getAttemptAnswer = { Resource.Success(strictAttempt()) }
        repository.inFlight = CompletableDeferred()
        vm.retry()
        runCurrent()
        assertFalse(vm.uiState.value.integrityActive)
        advanceTimeBy(2 * LeaveReporter.RESEND_INTERVAL_MS)
        runCurrent()
        assertEquals(2, repository.appSwitchReportIds.size)

        repository.inFlight!!.complete(Unit)
        runCurrent()
        assertTrue(vm.uiState.value.integrityActive)
        assertEquals("the reload resends at once, still offline", 3, repository.appSwitchReportIds.size)

        repository.appSwitchAnswer = { Resource.Success(appSwitchResult()) }
        advanceTimeBy(LeaveReporter.RESEND_INTERVAL_MS)
        runCurrent()

        assertEquals(4, repository.appSwitchReportIds.size)
        assertEquals(1, repository.appSwitchReportIds.distinct().size)
        assertTrue(repository.calls.none { it.startsWith("saveQuizAnswers") })
    }

    @Test
    fun `a leave that fails during a submit that then fails goes out on the resend tick`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        repository.submitQuizAnswer = { Resource.Error("Gagal mengumpulkan") }
        val vm = startedWith(strictAttempt())
        repository.writeGate = CompletableDeferred()
        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()

        repository.inFlight = CompletableDeferred()
        vm.submit()
        runCurrent()
        repository.writeGate!!.complete(Unit)
        runCurrent()
        repository.inFlight!!.complete(Unit)
        runCurrent()
        assertTrue(vm.uiState.value.integrityActive)

        repository.appSwitchAnswer = { Resource.Success(appSwitchResult()) }
        advanceTimeBy(LeaveReporter.RESEND_INTERVAL_MS)
        runCurrent()

        assertEquals(2, repository.appSwitchReportIds.size)
        assertEquals(1, repository.appSwitchReportIds.distinct().size)
        assertTrue(repository.calls.none { it.startsWith("saveQuizAnswers") })
    }

    @Test
    fun `a waiting back-out is dropped when the leave before it locks the attempt`() = quizTest {
        repository.writeGate = CompletableDeferred()
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = startedWith(strictAttempt(appSwitchCount = 2))
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()
        vm.leave()
        repository.writeGate?.complete(Unit)
        runCurrent()

        assertEquals(1, reports())
        assertTrue(effects.none { it == QuizAttemptEffect.Leave })
        assertEquals(QuizAttemptStatus.LOCKED, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isLeaving)
    }

    /** The timer ran out while the back-out was being reported: popping would cancel its submit. */
    @Test
    fun `a back-out that settles during a submit leaves the submit to finish`() = quizTest {
        repository.writeGate = CompletableDeferred()
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.leave()
        runCurrent()
        repository.inFlight = CompletableDeferred()
        vm.submit()
        runCurrent()
        repository.writeGate?.complete(Unit)
        runCurrent()

        assertTrue(effects.none { it == QuizAttemptEffect.Leave })
        assertTrue(vm.uiState.value.isSubmitting)
        assertFalse(vm.uiState.value.isLeaving)
        assertEquals("the back-out was counted all the same", 1, vm.uiState.value.appSwitchCount)
    }

    /** Popping would cancel the submit and leave the attempt open, with the leave unreported. */
    @Test
    fun `nothing leaves while the attempt is being submitted`() = quizTest {
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)
        repository.inFlight = CompletableDeferred()
        vm.submit()
        runCurrent()
        assertTrue(vm.uiState.value.isSubmitting)

        vm.leave()
        runCurrent()

        assertEquals(0, reports())
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `the leave dialog prices the back-out from the attempt`() {
        val open = QuizAttemptUiState(
            quiz = quizRef(enforceIntegrity = true, appSwitchLimit = 3),
            status = QuizAttemptStatus.IN_PROGRESS,
        )

        assertEquals(BackOutCost.Counted(warningsLeft = 2), open.backOutCost)
        assertEquals(BackOutCost.Locks, open.copy(appSwitchCount = 2).backOutCost)
        assertEquals(BackOutCost.Free, open.copy(quiz = quizRef()).backOutCost)
        assertEquals(BackOutCost.Free, open.copy(status = QuizAttemptStatus.LOCKED).backOutCost)
    }

    // ---- what the student is told ----

    @Test
    fun `a counted leave warns with the chances left and records the new count`() = quizTest {
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(appSwitchCount = 1, remainingWarnings = 2)) }
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(1, vm.uiState.value.appSwitchCount)
        assertEquals(
            listOf<QuizAttemptEffect>(QuizAttemptEffect.ShowAppSwitchWarning("Pelanggaran terdeteksi! Sisa peringatan: 2.")),
            effects,
        )
    }

    @Test
    fun `the leave before the lock says it is the last`() = quizTest {
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(appSwitchCount = 2, remainingWarnings = 1)) }
        val vm = startedWith(strictAttempt(appSwitchCount = 1))
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(
            listOf<QuizAttemptEffect>(
                QuizAttemptEffect.ShowAppSwitchWarning("Pelanggaran terakhir! Kuis otomatis terkunci jika terulang."),
            ),
            effects,
        )
    }

    /** An unchanged count is the server's no-op (integrity switched off since the attempt loaded). */
    @Test
    fun `an unchanged count warns about nothing`() = quizTest {
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(appSwitchCount = 1, remainingWarnings = 2)) }
        val vm = startedWith(strictAttempt(appSwitchCount = 1))
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        runCurrent()

        assertTrue(effects.isEmpty())
    }

    @Test
    fun `a failed report changes nothing on screen`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        runCurrent()

        assertTrue(effects.isEmpty())
        assertEquals(0, vm.uiState.value.appSwitchCount)
        assertEquals(QuizAttemptStatus.IN_PROGRESS, vm.uiState.value.status)
    }

    // ---- the lock ----

    @Test
    fun `the lock shows the locked result and stops the clock`() = quizTest {
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = startedWith(strictAttempt(appSwitchCount = 2))
        assertTrue(vm.uiState.value.remainingSeconds != null)

        vm.onAppBackgrounded()
        runCurrent()
        advanceTimeBy(3_000)
        runCurrent()

        val state = vm.uiState.value
        assertEquals(QuizAttemptStatus.LOCKED, state.status)
        assertTrue(state.isLockedOut)
        assertTrue(state.isFinished)
        assertFalse(state.integrityActive)
        assertNull(state.remainingSeconds)
        assertNull(state.totalScore)
        assertFalse("submitQuizAttempt" in repository.calls)
    }

    @Test
    fun `the lock drops a pending autosave and refuses further edits`() = quizTest {
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = startedWith(strictAttempt(appSwitchCount = 2))

        vm.onAnswerChange("question-1", AnswerResponse.Essay("setengah jalan"))
        vm.onAppBackgrounded()
        runCurrent()
        vm.onAnswerChange("question-1", AnswerResponse.Essay("sesudah terkunci"))
        advanceTimeBy(2_000)
        runCurrent()

        assertFalse("saveQuizAnswers" in repository.calls)
    }

    /** A save already sent when the lock lands fails on a closed attempt; that is not news. */
    @Test
    fun `a save in flight when the lock lands leaves no save error behind`() = quizTest {
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = startedWith(strictAttempt(appSwitchCount = 2))
        val saveGate = CompletableDeferred<Unit>()
        repository.writeGate = saveGate
        repository.saveQuizAnswersAnswer = { Resource.Error("Pengerjaan sudah ditutup") }

        vm.onAnswerChange("question-1", AnswerResponse.Essay("setengah jalan"))
        advanceTimeBy(1_000)
        runCurrent()
        assertTrue("the autosave is parked mid-flight", "saveQuizAnswers" in repository.calls)

        repository.writeGate = null
        vm.onAppBackgrounded()
        runCurrent()
        assertEquals(QuizAttemptStatus.LOCKED, vm.uiState.value.status)

        saveGate.complete(Unit)
        runCurrent()

        assertNull(vm.uiState.value.saveError)
        assertFalse(vm.uiState.value.isSaving)
    }

    // ---- asking for pinning again ----

    @Test
    fun `a return after a settled leave asks for pinning again`() = quizTest {
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        runCurrent()
        vm.onAppForegrounded()

        assertEquals(1, vm.uiState.value.lockTaskRequest)
    }

    /** The report could still lock the attempt, and a pin prompt cannot be taken back once shown. */
    @Test
    fun `a return while the leave is still being reported waits for the report`() = quizTest {
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        vm.onAppForegrounded()
        assertEquals(0, vm.uiState.value.lockTaskRequest)

        runCurrent()

        assertEquals(1, vm.uiState.value.lockTaskRequest)
    }

    @Test
    fun `a report that settles while still away asks for nothing until the return`() = quizTest {
        val vm = startedWith(strictAttempt())

        vm.onAppBackgrounded()
        runCurrent()

        assertEquals(0, vm.uiState.value.lockTaskRequest)
    }

    @Test
    fun `a leave that locks the attempt never asks for pinning again`() = quizTest {
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = startedWith(strictAttempt(appSwitchCount = 2))

        vm.onAppBackgrounded()
        vm.onAppForegrounded()
        runCurrent()

        assertEquals(QuizAttemptStatus.LOCKED, vm.uiState.value.status)
        assertEquals(0, vm.uiState.value.lockTaskRequest)
    }

    @Test
    fun `a loose quiz never asks for pinning`() = quizTest {
        val vm = startedWith(quizAttemptDetail(quiz = quizRef(dueAt = FAR_FUTURE)))

        vm.onAppBackgrounded()
        vm.onAppForegrounded()
        runCurrent()

        assertEquals(0, vm.uiState.value.lockTaskRequest)
    }

    // ---- when the lockdown holds ----

    @Test
    fun `the lockdown holds only while a strict attempt is open and being answered`() {
        val open = QuizAttemptUiState(
            quiz = quizRef(enforceIntegrity = true, appSwitchLimit = 3),
            status = QuizAttemptStatus.IN_PROGRESS,
        )

        assertTrue(open.integrityActive)
        assertFalse(open.copy(quiz = quizRef()).integrityActive)
        assertFalse(open.copy(isLoading = true).integrityActive)
        assertFalse(open.copy(error = "Kuis tidak ditemukan").integrityActive)
        assertFalse(open.copy(isSubmitting = true).integrityActive)
        assertFalse(open.copy(status = QuizAttemptStatus.SUBMITTED).integrityActive)
        assertFalse(open.copy(status = QuizAttemptStatus.LOCKED).integrityActive)
    }

    /** Nothing is pinned or counted until an attempt is really open (SG-735). */
    @Test
    fun `a start refused for the device shows why, locks nothing, and a retry asks again`() = quizTest {
        val refusal = "${LmsErrors.QUIZ_INTEGRITY_DEVICE_UNTRUSTED} (E-370042)"
        val vm = startedAnswering(Resource.Error(refusal, code = "E-370042"))

        assertEquals(refusal, vm.uiState.value.error)
        assertFalse(vm.uiState.value.integrityActive)

        repository.startAttemptAnswer = { Resource.Success(strictAttempt()) }
        vm.retry()
        runCurrent()

        assertNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.integrityActive)
    }

    // ---- harness ----

    private fun quizTest(body: suspend TestScope.() -> Unit) = tickingViewModelTest(built, body)

    private fun strictAttempt(
        status: QuizAttemptStatus = QuizAttemptStatus.IN_PROGRESS,
        appSwitchCount: Int = 0,
    ): QuizAttemptDetail = quizAttemptDetail(
        status = status,
        quiz = quizRef(dueAt = FAR_FUTURE, enforceIntegrity = true, appSwitchLimit = 3),
        questions = listOf(essayQuestion()),
        appSwitchCount = appSwitchCount,
    )

    private fun reports() = repository.calls.count { it.startsWith("reportQuizAppSwitch") }

    // A leave that counted nothing leaves the back-out's cost as the dialog showed it.
    private fun uncounted() = appSwitchResult(appSwitchCount = 0, remainingWarnings = 3)

    private fun TestScope.startedWith(attempt: QuizAttemptDetail): QuizAttemptViewModel =
        startedAnswering(Resource.Success(attempt))

    private fun TestScope.startedAnswering(answer: Resource<QuizAttemptDetail>): QuizAttemptViewModel {
        repository.startAttemptAnswer = { answer }
        return QuizAttemptViewModel(
            StartQuizAttemptUseCase(repository),
            GetQuizAttemptUseCase(repository),
            SaveQuizAnswersUseCase(repository),
            SubmitQuizAttemptUseCase(repository),
            ReportQuizAppSwitchUseCase(repository),
            ReportQuizLocationUseCase(repository),
            mockk(),
            ServerClock(),
            SavedStateHandle(),
            AppLeaveReportGate(now = { now }),
        ).also {
            built += it
            it.start("quiz-1", null)
            runCurrent()
            repository.calls.clear()
        }
    }
}
