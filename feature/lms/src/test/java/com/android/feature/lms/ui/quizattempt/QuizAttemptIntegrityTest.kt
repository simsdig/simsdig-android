package com.android.feature.lms.ui.quizattempt

import androidx.lifecycle.ViewModel
import com.android.core.assessment.integrity.AppLeaveReportGate
import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.FAR_FUTURE
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.appSwitchResult
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.ReportQuizAppSwitchUseCase
import com.android.feature.lms.domain.usecase.SaveQuizAnswersUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SubmitQuizAttemptUseCase
import com.android.feature.lms.essayQuestion
import com.android.feature.lms.quizAttemptDetail
import com.android.feature.lms.quizRef
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import com.android.feature.lms.tickingViewModelTest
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
        assertEquals(1, vm.uiState.value.appSwitchCount)
        assertFalse(vm.uiState.value.isLeaving)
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
        assertNull(vm.uiState.value.remainingSeconds)
        assertFalse(vm.uiState.value.isLeaving)
    }

    /** Otherwise airplane mode, a back-out and the browser would be a free look-up. */
    @Test
    fun `a back-out whose report fails stays on the attempt`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = startedWith(strictAttempt())
        val effects = record(vm.effect)

        vm.leave()
        runCurrent()

        assertEquals(
            listOf<QuizAttemptEffect>(
                QuizAttemptEffect.ShowToast("Gagal keluar dari kuis. Periksa koneksi internet lalu coba lagi."),
            ),
            effects,
        )
        assertEquals(QuizAttemptStatus.IN_PROGRESS, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isLeaving)
    }

    @Test
    fun `a failed back-out leaves the app watched as before`() = quizTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet") }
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

    @Test
    fun `the leave dialog counts down to the warnings left after backing out`() {
        val open = QuizAttemptUiState(
            quiz = quizRef(enforceIntegrity = true, appSwitchLimit = 3),
            status = QuizAttemptStatus.IN_PROGRESS,
        )

        assertEquals(2, open.warningsLeftAfterLeaving)
        assertEquals(1, open.copy(appSwitchCount = 1).warningsLeftAfterLeaving)
        assertEquals("the back-out locks", 0, open.copy(appSwitchCount = 2).warningsLeftAfterLeaving)
        assertEquals("a lowered limit locks too", 0, open.copy(appSwitchCount = 5).warningsLeftAfterLeaving)
        assertNull("a loose quiz costs nothing", open.copy(quiz = quizRef()).warningsLeftAfterLeaving)
        assertNull(open.copy(status = QuizAttemptStatus.LOCKED).warningsLeftAfterLeaving)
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
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(appSwitchCount = 2, remainingWarnings = 0)) }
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

    private fun TestScope.startedWith(attempt: QuizAttemptDetail): QuizAttemptViewModel {
        repository.startAttemptAnswer = { Resource.Success(attempt) }
        return QuizAttemptViewModel(
            StartQuizAttemptUseCase(repository),
            GetQuizAttemptUseCase(repository),
            SaveQuizAnswersUseCase(repository),
            SubmitQuizAttemptUseCase(repository),
            ReportQuizAppSwitchUseCase(repository),
            AppLeaveReportGate(now = { now }),
        ).also {
            built += it
            it.start("quiz-1", null)
            runCurrent()
            repository.calls.clear()
        }
    }
}
