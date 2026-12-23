package com.android.feature.cbt.ui.examrunner

import com.android.core.assessment.integrity.BackOutCost
import com.android.core.common.Resource
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.ExamRunnerHarness
import com.android.feature.cbt.appSwitchResult
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.DebugSetting
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.examDetail
import io.mockk.coVerify
import com.android.feature.cbt.question
import com.android.feature.cbt.record
import com.android.feature.cbt.runnerTest
import com.android.feature.cbt.settle
import com.android.feature.cbt.settleAfter
import com.android.core.assessment.location.AssessmentLocation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The three things watching a student mid-exam: the app-switch counter (AND-51/AND-59), the device
 * integrity monitor (AND-64/65/66) and the mock-location check (AND-59).
 *
 * They react in deliberately different ways, and that is most of what is pinned here. An app-switch
 * lock is scored server-side, so the runner leaves for the result screen and "Selesai Ujian" goes
 * away with it. An integrity finding and a spoofed position are client-side only — CR-539's
 * violation endpoint records evidence and never touches the attempt's status — so the attempt stays
 * open server-side, answering stops, and handing in stays available. Treating those two the same
 * would strand a student's saved answers unsubmitted.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamRunnerIntegrityTest {

    private val harness = ExamRunnerHarness()
    private val repository = harness.repository

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- leaving the app -------------------------------------------------------------------------

    /**
     * One violation per leave. A single departure can dispatch several ON_STOPs — an activity
     * recreate, an OEM's overview animation — and each report increments a counter that locks
     * someone out of their exam, so a second report waits for an actual return *and* for the
     * coalescing window to pass.
     */
    @Test
    fun `one departure is reported once, however many times ON_STOP fires`() = harness.runnerTest {
        val vm = loadedRunner()

        vm.onAppBackgrounded()
        settle()
        vm.onAppBackgrounded()
        settle()

        assertEquals(listOf("attempt-1"), repository.appSwitchCalls)
    }

    @Test
    fun `a return to the exam is not enough on its own — the coalescing window has to pass too`() =
        harness.runnerTest {
            val vm = loadedRunner()

            vm.onAppBackgrounded()
            settle()
            vm.onAppForegrounded()
            vm.onAppBackgrounded()
            settle()

            assertEquals("a stop-start-stop flicker is one leave", 1, repository.appSwitchCalls.size)

            harness.elapsedRealtimeMs += 1_500
            vm.onAppBackgrounded()
            settle()

            assertEquals(2, repository.appSwitchCalls.size)
        }

    @Test
    fun `a genuine second departure after the window is reported`() = harness.runnerTest {
        val vm = loadedRunner()

        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        harness.elapsedRealtimeMs += 30_000
        vm.onAppBackgrounded()
        settle()

        assertEquals(2, repository.appSwitchCalls.size)
    }

    @Test
    fun `nothing is reported while the attempt is still loading`() = harness.runnerTest {
        repository.attemptInFlight = CompletableDeferred()
        val vm = harness.started()
        settle()

        vm.onAppBackgrounded()
        settle()

        assertTrue(repository.appSwitchCalls.isEmpty())
    }

    @Test
    fun `nothing is reported once the paper is locked`() = harness.runnerTest {
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(status = ExamAttemptStatus.SUBMITTED))
        }
        val vm = harness.started()
        settle()

        vm.onAppBackgrounded()
        settle()

        assertTrue(repository.appSwitchCalls.isEmpty())
    }

    /**
     * A no-op response — the exam has `enforceIntegrity` off, so the server counted nothing — leaves
     * the count where it was, and that is exactly how the runner tells the two apart. Warning on it
     * would put a violation toast over a live exam that recorded no violation.
     */
    @Test
    fun `a report that did not move the count raises no warning`() = harness.runnerTest {
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(appSwitchCount = 0, remainingWarnings = 3)) }
        val vm = loadedRunner()
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        settle()

        assertTrue(effects.filterIsInstance<ExamRunnerEffect.ShowAppSwitchWarning>().isEmpty())
        assertEquals(0, vm.uiState.value.appSwitchCount)
    }

    @Test
    fun `a report that moved the count warns with the warnings left`() = harness.runnerTest {
        repository.appSwitchAnswer = { Resource.Success(appSwitchResult(appSwitchCount = 1, remainingWarnings = 2)) }
        val vm = loadedRunner()
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        settle()

        assertEquals(
            listOf(ExamRunnerEffect.ShowAppSwitchWarning("Pelanggaran terdeteksi! Sisa peringatan: 2.")),
            effects,
        )
        assertEquals(1, vm.uiState.value.appSwitchCount)
    }

    /** Core locks once the count reaches the limit, so one warning left means the next leave locks. */
    @Test
    fun `the last warning before the lock says so instead of counting down to one`() =
        harness.runnerTest {
            repository.appSwitchAnswer = {
                Resource.Success(appSwitchResult(appSwitchCount = 2, remainingWarnings = 1))
            }
            val vm = loadedRunner()
            val effects = record(vm.effect)

            vm.onAppBackgrounded()
            settle()

            assertEquals(
                listOf(
                    ExamRunnerEffect.ShowAppSwitchWarning(
                        "Pelanggaran terakhir! Ujian otomatis terkunci jika terulang.",
                    ),
                ),
                effects,
            )
        }

    /**
     * Reaching the limit is scored exactly like a normal submit server-side, so the runner stops the
     * clock and routes away just as its own submit path does — with `locked = true`, so the result
     * screen shows a lockout rather than a finish.
     */
    @Test
    fun `reaching the limit routes to a locked result and stops every loop`() = harness.runnerTest {
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = loadedRunner()
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        settle()

        assertEquals(
            listOf(ExamRunnerEffect.NavigateToResult("exam-1", "attempt-1", locked = true)),
            effects,
        )
        assertTrue(vm.uiState.value.isAppSwitchLocked)
        assertFalse("a locked attempt is already scored — there is nothing to hand in", vm.uiState.value.canFinish)

        val reportsSoFar = repository.locationReportCalls.size
        settleAfter(600_000)
        assertEquals(reportsSoFar, repository.locationReportCalls.size)
    }

    @Test
    fun `a failed app-switch report is swallowed rather than shown over live exam content`() =
        harness.runnerTest {
            repository.appSwitchAnswer = { Resource.Error("Terjadi kesalahan server") }
            val vm = loadedRunner()
            val effects = record(vm.effect)

            vm.onAppBackgrounded()
            settle()

            assertTrue(effects.isEmpty())
            assertNull(vm.uiState.value.error)
            assertFalse(vm.uiState.value.isLocked)
        }

    @Test
    fun `a leave that failed to send is resent under the same id when the student returns`() =
        harness.runnerTest {
            repository.appSwitchAnswer = { call ->
                if (call == 1) Resource.Error("Masalah koneksi internet", isOffline = true)
                else Resource.Success(appSwitchResult())
            }
            val vm = integrityRunner()

            vm.onAppBackgrounded()
            settle()
            vm.onAppForegrounded()
            settle()

            val (sent, resent) = repository.appSwitchReportIds
            assertEquals(sent, resent)
            assertEquals(1, vm.uiState.value.appSwitchCount)
            assertEquals(1, vm.uiState.value.lockTaskRequest)
        }

    @Test
    fun `a leave still unsent on return goes out once a later request gets through`() =
        harness.runnerTest {
            var online = false
            repository.appSwitchAnswer = {
                if (online) Resource.Success(appSwitchResult())
                else Resource.Error("Masalah koneksi internet", isOffline = true)
            }
            val vm = integrityRunner()

            vm.onAppBackgrounded()
            settle()
            vm.onAppForegrounded()
            settle()
            assertEquals(2, repository.appSwitchCalls.size)

            online = true
            settleAfter(30_000)

            assertEquals(3, repository.appSwitchCalls.size)
            assertEquals(1, repository.appSwitchReportIds.distinct().size)
            assertEquals(1, vm.uiState.value.appSwitchCount)
        }

    @Test
    fun `a leave Core refused is not resent`() = harness.runnerTest {
        repository.appSwitchAnswer = { Resource.Error(CbtErrors.ATTEMPT_CLOSED, isRefused = true) }
        val vm = integrityRunner()

        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        settleAfter(60_000)

        assertEquals(1, repository.appSwitchCalls.size)
    }

    @Test
    fun `an unsent leave goes out before the next one, each under its own id`() = harness.runnerTest {
        var calls = 0
        repository.appSwitchAnswer = {
            calls++
            if (calls <= 2) Resource.Error("Masalah koneksi internet", isOffline = true)
            else Resource.Success(appSwitchResult())
        }
        val vm = integrityRunner()

        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        settle()
        harness.elapsedRealtimeMs += 30_000
        vm.onAppBackgrounded()
        settle()

        val ids = repository.appSwitchReportIds
        assertEquals(4, ids.size)
        assertEquals(listOf(ids[0], ids[0], ids[0]), ids.take(3))
        assertTrue(ids[3] != ids[0])
    }

    // ---- backing out (SG-273) ---------------------------------------------------------------------

    /** The pop that follows stops the runner's lifecycle too; that is the same leave, not a second. */
    @Test
    fun `backing out of an integrity exam is one leave, reported before the runner goes`() =
        harness.runnerTest {
            val vm = integrityRunner()
            val effects = record(vm.effect)

            vm.leave()
            assertTrue(vm.uiState.value.isLeaving)
            assertTrue("nothing leaves before the report is in", effects.isEmpty())
            settle()
            vm.onAppBackgrounded()
            settle()

            assertEquals(listOf("attempt-1"), repository.appSwitchCalls)
            assertEquals(listOf<ExamRunnerEffect>(ExamRunnerEffect.Leave), effects)
            assertEquals(1, vm.uiState.value.appSwitchCount)
            assertEquals(
                "the dialog keeps the cost that was confirmed",
                BackOutCost.Counted(warningsLeft = 2),
                vm.uiState.value.leaveDialogCost,
            )
        }

    /** The dialog said leaving is free, so no report on a slow line holds the student behind a spinner. */
    @Test
    fun `backing out of an exam without integrity leaves without a report`() = harness.runnerTest {
        val vm = loadedRunner()
        val effects = record(vm.effect)

        vm.leave()
        settle()
        vm.onAppBackgrounded()
        settle()

        assertTrue(repository.appSwitchCalls.isEmpty())
        assertEquals(listOf<ExamRunnerEffect>(ExamRunnerEffect.Leave), effects)
    }

    @Test
    fun `backing out of a finished exam leaves without a report`() = harness.runnerTest {
        repository.attemptAnswer = { Resource.Success(examAttemptDetail(status = ExamAttemptStatus.SUBMITTED)) }
        val vm = harness.started()
        settle()
        val effects = record(vm.effect)

        vm.leave()
        settle()

        assertTrue(repository.appSwitchCalls.isEmpty())
        assertEquals(listOf<ExamRunnerEffect>(ExamRunnerEffect.Leave), effects)
    }

    @Test
    fun `a back-out that reaches the limit routes to the locked result`() = harness.runnerTest {
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = integrityRunner()
        val effects = record(vm.effect)

        vm.leave()
        settle()

        assertEquals(
            listOf<ExamRunnerEffect>(ExamRunnerEffect.NavigateToResult("exam-1", "attempt-1", locked = true)),
            effects,
        )
        assertTrue(vm.uiState.value.isAppSwitchLocked)
    }

    /** Otherwise airplane mode, a back-out and the browser would be a free look-up. */
    @Test
    fun `an offline back-out stays on an integrity exam`() = harness.runnerTest {
        repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = integrityRunner()
        val effects = record(vm.effect)

        vm.leave()
        settle()

        assertEquals(
            listOf<ExamRunnerEffect>(
                ExamRunnerEffect.ShowLeaveFailed("Gagal keluar dari ujian. Periksa koneksi internet lalu coba lagi."),
            ),
            effects,
        )
        assertTrue(vm.uiState.value.integrityActive)
        assertFalse(vm.uiState.value.isLeaving)
        assertEquals("pinning is asked for again", 1, vm.uiState.value.lockTaskRequest)
    }

    /** A closed attempt or a dead session would otherwise keep the student here until the timer runs out. */
    @Test
    fun `a back-out the server refuses still leaves`() = harness.runnerTest {
        repository.appSwitchAnswer = { Resource.Error(CbtErrors.ATTEMPT_CLOSED, isRefused = true) }
        val vm = integrityRunner()
        val effects = record(vm.effect)

        vm.leave()
        settle()

        assertEquals(listOf<ExamRunnerEffect>(ExamRunnerEffect.Leave), effects)
    }

    /** A 5xx, a captive portal's page or a blocked endpoint is no more a way out than airplane mode. */
    @Test
    fun `a back-out the server fails to answer stays on an integrity exam`() = harness.runnerTest {
        repository.appSwitchAnswer = { Resource.Error(CbtErrors.SERVER_ERROR) }
        val vm = integrityRunner()
        val effects = record(vm.effect)

        vm.leave()
        settle()

        assertEquals(
            "the student's line is not blamed for Core's failure",
            listOf<ExamRunnerEffect>(ExamRunnerEffect.ShowLeaveFailed("Gagal keluar dari ujian karena belum tercatat. Coba lagi sebentar lagi.")),
            effects,
        )
        assertTrue(vm.uiState.value.integrityActive)
    }

    /** The timer ran out while the back-out was being reported: popping would cancel its submit. */
    @Test
    fun `a back-out that settles during a submit leaves the submit to finish`() = harness.runnerTest {
        repository.appSwitchInFlight = CompletableDeferred()
        val vm = integrityRunner()
        val effects = record(vm.effect)

        vm.leave()
        settle()
        repository.submitInFlight = CompletableDeferred()
        vm.submit()
        settle()
        repository.appSwitchInFlight?.complete(Unit)
        settle()

        assertTrue(effects.none { it == ExamRunnerEffect.Leave })
        assertTrue(vm.uiState.value.isSubmitting)
        assertFalse(vm.uiState.value.isLeaving)
        assertEquals("the back-out was counted all the same", 1, vm.uiState.value.appSwitchCount)
    }

    /** The leave held during the back-out passed the gate then, so a repeated stop of it is still one leave. */
    @Test
    fun `a leave held during a back-out is reported once, however many stops it dispatches`() =
        harness.runnerTest {
            repository.appSwitchAnswer = { call ->
                if (call == 1) {
                    Resource.Error("Masalah koneksi internet", isOffline = true)
                } else {
                    Resource.Success(appSwitchResult())
                }
            }
            repository.appSwitchInFlight = CompletableDeferred()
            val vm = integrityRunner()

            vm.leave()
            settle()
            vm.onAppBackgrounded()
            repository.appSwitchInFlight?.complete(Unit)
            settle()
            harness.elapsedRealtimeMs += 2_000
            vm.onAppBackgrounded()
            settle()

            assertEquals(2, repository.appSwitchCalls.size)
        }

    /** The student came back, confirmed Keluar, then left again before the leave before it settled. */
    @Test
    fun `a leave of the app while a back-out waits is held for it`() = harness.runnerTest {
        repository.appSwitchAnswer = { call ->
            when (call) {
                1 -> Resource.Success(uncounted())
                2 -> Resource.Error("Masalah koneksi internet", isOffline = true)
                else -> Resource.Success(appSwitchResult())
            }
        }
        repository.appSwitchInFlight = CompletableDeferred()
        val vm = integrityRunner()

        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        vm.leave()
        harness.elapsedRealtimeMs += 2_000
        vm.onAppBackgrounded()
        repository.appSwitchInFlight?.complete(Unit)
        settle()

        assertEquals("the leave, the failed back-out, then the leave held for it", 3, repository.appSwitchCalls.size)
    }

    @Test
    fun `a leave of the app during an offline back-out is reported once the back-out fails`() =
        harness.runnerTest {
            repository.appSwitchAnswer = { call ->
                if (call == 1) {
                    Resource.Error("Masalah koneksi internet", isOffline = true)
                } else {
                    Resource.Success(appSwitchResult())
                }
            }
            repository.appSwitchInFlight = CompletableDeferred()
            val vm = integrityRunner()

            vm.leave()
            settle()
            vm.onAppBackgrounded()
            settle()
            assertEquals("one report in flight", 1, repository.appSwitchCalls.size)

            repository.appSwitchInFlight?.complete(Unit)
            settle()

            assertEquals(2, repository.appSwitchCalls.size)
            assertEquals(1, vm.uiState.value.appSwitchCount)
        }

    @Test
    fun `a back-out confirmed while a leave is being reported waits for it`() = harness.runnerTest {
        repository.appSwitchInFlight = CompletableDeferred()
        repository.appSwitchAnswer = { Resource.Success(uncounted()) }
        val vm = integrityRunner()
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        vm.leave()
        settle()
        assertTrue(vm.uiState.value.isLeaving)
        assertEquals(1, repository.appSwitchCalls.size)

        repository.appSwitchInFlight?.complete(Unit)
        settle()

        assertEquals(2, repository.appSwitchCalls.size)
        assertEquals(ExamRunnerEffect.Leave, effects.last())
        assertEquals(0, vm.uiState.value.lockTaskRequest)
    }

    /** The dialog priced the back-out before that leave counted: the new price needs the student's word. */
    @Test
    fun `a waiting back-out asks again when the leave before it changed its cost`() = harness.runnerTest {
        repository.appSwitchInFlight = CompletableDeferred()
        val vm = integrityRunner()
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        vm.leave()
        repository.appSwitchInFlight?.complete(Unit)
        settle()

        assertEquals("only the leave", 1, repository.appSwitchCalls.size)
        assertEquals(ExamRunnerEffect.ConfirmLeave, effects.last())
        assertFalse(vm.uiState.value.isLeaving)
        assertEquals(BackOutCost.Counted(warningsLeft = 1), vm.uiState.value.leaveDialogCost)
    }

    /** Core counts a reportId once (SG-307), so a back-out whose reply was lost is not counted twice. */
    @Test
    fun `a retried back-out resends its report, after the unsent leave of the app between`() =
        harness.runnerTest {
            repository.appSwitchAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
            val vm = integrityRunner()

            vm.leave()
            settle()
            vm.onAppBackgrounded()
            settle()
            vm.onAppForegrounded()
            vm.leave()
            settle()

            val (backOut, leave, resentLeave, retry) = repository.appSwitchReportIds
            assertEquals(backOut, retry)
            assertEquals(leave, resentLeave)
            assertTrue(leave != backOut)
        }

    @Test
    fun `a waiting back-out is dropped when the leave before it locks the attempt`() = harness.runnerTest {
        repository.appSwitchInFlight = CompletableDeferred()
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = integrityRunner()
        val effects = record(vm.effect)

        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        vm.leave()
        repository.appSwitchInFlight?.complete(Unit)
        settle()

        assertEquals(1, repository.appSwitchCalls.size)
        assertEquals(
            listOf<ExamRunnerEffect>(ExamRunnerEffect.NavigateToResult("exam-1", "attempt-1", locked = true)),
            effects,
        )
    }

    @Test
    fun `the leave dialog prices the back-out from the attempt`() {
        val open = ExamRunnerUiState(isLoading = false, enforceIntegrity = true, appSwitchLimit = 3)

        assertEquals(BackOutCost.Counted(warningsLeft = 2), open.backOutCost)
        assertEquals(BackOutCost.Locks, open.copy(appSwitchCount = 2).backOutCost)
        assertEquals(BackOutCost.Free, open.copy(enforceIntegrity = false).backOutCost)
        assertEquals(BackOutCost.Free, open.copy(isSubmitted = true).backOutCost)
    }

    // ---- asking for pinning again ----------------------------------------------------------------

    /**
     * Pinning is asked for again on a return, but never while the leave is still being reported: on
     * the pinning tier the system's confirmation cannot be taken back, so asking before a report that
     * locks the attempt leaves "App is pinned" over the locked result.
     */
    @Test
    fun `a return after a settled leave asks for pinning again`() = harness.runnerTest {
        val vm = integrityRunner()

        vm.onAppBackgrounded()
        settle()
        assertEquals("nothing is asked for while the student is still away", 0, vm.uiState.value.lockTaskRequest)
        vm.onAppForegrounded()

        assertEquals(1, vm.uiState.value.lockTaskRequest)
    }

    @Test
    fun `a return while the leave is still being reported waits for the report`() = harness.runnerTest {
        val vm = integrityRunner()

        vm.onAppBackgrounded()
        vm.onAppForegrounded()
        assertEquals(0, vm.uiState.value.lockTaskRequest)

        settle()

        assertEquals(1, vm.uiState.value.lockTaskRequest)
    }

    @Test
    fun `a leave that locks the attempt never asks for pinning again`() = harness.runnerTest {
        repository.appSwitchAnswer = {
            Resource.Success(appSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true))
        }
        val vm = integrityRunner()

        vm.onAppBackgrounded()
        vm.onAppForegrounded()
        settle()

        assertTrue(vm.uiState.value.isAppSwitchLocked)
        assertEquals(0, vm.uiState.value.lockTaskRequest)
    }

    @Test
    fun `an exam that does not enforce integrity never asks for pinning`() = harness.runnerTest {
        val vm = loadedRunner()

        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()

        assertEquals(0, vm.uiState.value.lockTaskRequest)
    }

    // ---- device integrity ------------------------------------------------------------------------

    /**
     * Monitoring needs both halves: the attempt, to know it is IN_PROGRESS and worth reporting on,
     * and the exam, to know whether a finding blocks. Starting on whichever landed first would let
     * the very first emission — the runner's own re-check — be judged against a default
     * `enforceIntegrity` of false and then never fire again.
     */
    @Test
    fun `monitoring waits for the exam settings, not just for the attempt`() = harness.runnerTest {
        repository.examDetailInFlight = CompletableDeferred()
        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING)))

        harness.started()
        settle()
        assertTrue("nothing may be judged before enforceIntegrity is known", repository.integrityViolationCalls.isEmpty())

        repository.examDetailInFlight!!.complete(Unit)
        settle()

        assertEquals(listOf("DEBUGGING"), repository.integrityViolationCalls.map { it.first })
    }

    @Test
    fun `a read-only attempt is never monitored — it is already over`() = harness.runnerTest {
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(status = ExamAttemptStatus.SUBMITTED))
        }
        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.ROOT)))

        harness.started()
        settle()

        assertTrue(repository.integrityViolationCalls.isEmpty())
    }

    /**
     * The monitor re-emits the whole picture on every change — a display unplugged while an
     * accessibility service stays on re-reports nothing — and each report appends an evidence row
     * server-side, so a set of what has been seen is what keeps the record honest.
     */
    @Test
    fun `each signal is reported at most once per attempt, however often it is seen`() =
        harness.runnerTest {
            loadedRunner()

            harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING)))
            settle()
            harness.integritySignals.tryEmit(
                listOf(
                    ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING),
                    ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY),
                ),
            )
            settle()
            harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY)))
            settle()

            assertEquals(
                listOf("DEBUGGING", "EXTERNAL_DISPLAY"),
                repository.integrityViolationCalls.map { it.first },
            )
        }

    @Test
    fun `screen recording is reported through the same once-per-attempt gate`() = harness.runnerTest {
        // It arrives from the runner screen rather than the checker — WindowManager's callback needs
        // a window — but it must not be able to double-report by coming in on a different door.
        val vm = loadedRunner()

        vm.onScreenRecordingDetected()
        settle()
        vm.onScreenRecordingDetected()
        settle()
        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.SCREEN_RECORDING)))
        settle()

        assertEquals(listOf("SCREEN_RECORDING"), repository.integrityViolationCalls.map { it.first })
    }

    @Test
    fun `the evidence carries what tripped the signal, not just the signal`() = harness.runnerTest {
        loadedRunner()

        harness.integritySignals.tryEmit(
            listOf(
                ExamIntegrityFinding(
                    ExamIntegritySignal.ACCESSIBILITY_SERVICE,
                    detail = "com.example.remote/.RemoteService",
                ),
            ),
        )
        settle()

        assertEquals(
            "ACCESSIBILITY_SERVICE" to "com.example.remote/.RemoteService",
            repository.integrityViolationCalls.single(),
        )
    }

    /**
     * With `enforceIntegrity` off the endpoint stores nothing and the exam carries on untouched, but
     * the report still goes out — the evidence trail is what the committee reads either way, and
     * only the refusal is withheld.
     */
    @Test
    fun `a finding on an exam that does not enforce integrity is reported but never blocks`() =
        harness.runnerTest {
            val vm = loadedRunner()
            val effects = record(vm.effect)

            harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY)))
            settle()

            assertEquals(1, repository.integrityViolationCalls.size)
            assertNull(vm.uiState.value.integrityBlock)
            assertFalse(vm.uiState.value.isLocked)
            assertTrue(effects.isEmpty())
        }

    @Test
    fun `a finding on an integrity exam stops answering but leaves the way out open`() =
        harness.runnerTest {
            repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
            val vm = loadedRunner()
            val effects = record(vm.effect)

            harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.ROOT)))
            settle()

            assertEquals(ExamIntegritySignal.ROOT, vm.uiState.value.integrityBlock?.signal)
            assertTrue(vm.uiState.value.isLocked)
            assertTrue(
                "the attempt is still open server-side, so handing in must stay available",
                vm.uiState.value.canFinish,
            )
            assertEquals(
                listOf(ExamRunnerEffect.ShowIntegrityBlocked(ExamIntegritySignal.ROOT.message)),
                effects,
            )
        }

    @Test
    fun `a second finding does not overwrite the one that stopped the attempt`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        val vm = loadedRunner()

        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.ROOT)))
        settle()
        vm.onScreenRecordingDetected()
        settle()

        assertEquals(ExamIntegritySignal.ROOT, vm.uiState.value.integrityBlock?.signal)
    }

    @Test
    fun `developer options on its own is reported but does not stop the attempt`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        val vm = loadedRunner()

        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.DEVELOPER_OPTIONS)))
        settle()

        assertNull(vm.uiState.value.integrityBlock)
        assertEquals(listOf("DEBUGGING" to "developer_options"), repository.integrityViolationCalls)
    }

    @Test
    fun `usb debugging switched on after developer options is reported again and stops the attempt`() =
        harness.runnerTest {
            repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
            val vm = loadedRunner()

            harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.DEVELOPER_OPTIONS)))
            settle()
            harness.integritySignals.tryEmit(
                listOf(debugging(DebugSetting.USB_DEBUGGING, DebugSetting.DEVELOPER_OPTIONS)),
            )
            settle()

            assertEquals(
                listOf("DEBUGGING" to "developer_options", "DEBUGGING" to "adb,developer_options"),
                repository.integrityViolationCalls,
            )
            assertEquals(ExamIntegritySignal.DEBUGGING, vm.uiState.value.integrityBlock?.signal)
        }

    @Test
    fun `a blocked attempt stops feeding the monitor anything more to judge`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        loadedRunner()

        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.ROOT)))
        settle()
        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY)))
        settle()

        assertEquals(listOf("ROOT"), repository.integrityViolationCalls.map { it.first })
    }

    // ---- a block that lifts (SG-460) ------------------------------------------------------------

    /**
     * A student told to switch USB debugging off and "coba lagi" must be able to: the runner keeps
     * watching while blocked, and once the setting is off the attempt is live again, reports included.
     */
    @Test
    fun `switching usb debugging off lifts the block and answering resumes`() = harness.runnerTest {
        val vm = integrityRunner()
        val effects = record(vm.effect)

        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.USB_DEBUGGING, DebugSetting.DEVELOPER_OPTIONS)))
        settle()
        assertTrue(vm.uiState.value.isLocked)
        val reportsWhileBlocked = repository.locationReportCalls.size

        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.DEVELOPER_OPTIONS)))
        settle()

        assertNull(vm.uiState.value.integrityBlock)
        assertFalse(vm.uiState.value.isLocked)
        assertTrue(vm.uiState.value.integrityActive)
        assertTrue(effects.last() is ExamRunnerEffect.ShowIntegrityCleared)
        assertTrue(
            "the location report stopped at the block and has to start again",
            repository.locationReportCalls.size > reportsWhileBlocked,
        )
    }

    @Test
    fun `switching debugging on again after the block lifted is reported and blocks again`() =
        harness.runnerTest {
            val vm = integrityRunner()

            harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.USB_DEBUGGING)))
            settle()
            harness.integritySignals.tryEmit(emptyList())
            settle()
            harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.USB_DEBUGGING)))
            settle()

            assertEquals(listOf("DEBUGGING" to "adb", "DEBUGGING" to "adb"), repository.integrityViolationCalls)
            assertEquals(ExamIntegritySignal.DEBUGGING, vm.uiState.value.integrityBlock?.signal)
        }

    /**
     * The Developer Options button takes the student out of the exam while blocked, so that leave is not
     * reported. Lifting while they are still out would make the attempt live with nobody counting the time.
     */
    @Test
    fun `a block cleared while the student is in settings lifts only when they come back`() = harness.runnerTest {
        val vm = integrityRunner()

        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.USB_DEBUGGING)))
        settle()
        vm.onAppBackgrounded()
        settle()
        harness.integritySignals.tryEmit(emptyList())
        settle()

        assertEquals(ExamIntegritySignal.DEBUGGING, vm.uiState.value.integrityBlock?.signal)
        assertFalse(vm.uiState.value.isLive)

        vm.onAppForegrounded()
        settle()

        assertNull(vm.uiState.value.integrityBlock)
        assertTrue(vm.uiState.value.isLive)
        assertTrue("the leave happened while blocked, so it is not counted", repository.appSwitchCalls.isEmpty())
    }

    @Test
    fun `a block stays while another blocking finding is still on`() = harness.runnerTest {
        val vm = integrityRunner()
        val effects = record(vm.effect)
        val remote = ExamIntegrityFinding(ExamIntegritySignal.ACCESSIBILITY_SERVICE, detail = "com.example.remote")

        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.USB_DEBUGGING), remote))
        settle()
        harness.integritySignals.tryEmit(listOf(remote))
        settle()

        assertEquals(ExamIntegritySignal.DEBUGGING, vm.uiState.value.integrityBlock?.signal)
        assertTrue(effects.none { it is ExamRunnerEffect.ShowIntegrityCleared })
    }

    @Test
    fun `a debuggable build stays blocked`() = harness.runnerTest {
        val vm = integrityRunner()

        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.DEBUGGABLE_BUILD)))
        settle()
        harness.integritySignals.tryEmit(emptyList())
        settle()

        assertEquals(ExamIntegritySignal.DEBUGGING, vm.uiState.value.integrityBlock?.signal)
    }

    @Test
    fun `wireless debugging switched on after usb debugging is reported too`() = harness.runnerTest {
        loadedRunner()

        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.USB_DEBUGGING)))
        settle()
        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.USB_DEBUGGING, DebugSetting.WIRELESS_DEBUGGING)))
        settle()

        assertEquals(listOf("DEBUGGING" to "adb", "DEBUGGING" to "adb,adb_wifi"), repository.integrityViolationCalls)
    }

    @Test
    fun `a rooted device stays blocked whatever the monitor sees next`() = harness.runnerTest {
        val vm = integrityRunner()

        harness.integritySignals.tryEmit(listOf(ExamIntegrityFinding(ExamIntegritySignal.ROOT)))
        settle()
        harness.integritySignals.tryEmit(emptyList())
        settle()

        assertEquals(ExamIntegritySignal.ROOT, vm.uiState.value.integrityBlock?.signal)
    }

    /** Screen recording comes from a window callback the monitor never re-reads, so its silence proves nothing. */
    @Test
    fun `screen recording is not lifted by a clean monitor reading`() = harness.runnerTest {
        val vm = integrityRunner()

        vm.onScreenRecordingDetected()
        settle()
        harness.integritySignals.tryEmit(emptyList())
        settle()

        assertEquals(ExamIntegritySignal.SCREEN_RECORDING, vm.uiState.value.integrityBlock?.signal)
    }

    @Test
    fun `a block stays while the same setting is still on`() = harness.runnerTest {
        val vm = integrityRunner()

        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.WIRELESS_DEBUGGING)))
        settle()
        harness.integritySignals.tryEmit(listOf(debugging(DebugSetting.WIRELESS_DEBUGGING, DebugSetting.DEVELOPER_OPTIONS)))
        settle()

        assertEquals(ExamIntegritySignal.DEBUGGING, vm.uiState.value.integrityBlock?.signal)
    }

    // ---- a simulated position --------------------------------------------------------------------

    /**
     * The endpoint takes latitude/longitude and has no field to record a spoof, so the spoofed
     * position is never sent and the block is client-side — the same posture as an integrity
     * finding, and for the same reason: the attempt stays open server-side.
     */
    @Test
    fun `a simulated fix on an integrity exam stops the attempt and is never reported`() =
        harness.runnerTest {
            repository.examDetailAnswer = {
                Resource.Success(examDetail(enforceIntegrity = true, requireLocation = true))
            }
            harness.locationAnswer = { AssessmentLocation(-0.5, 117.1, isMock = true) }
            val vm = harness.started()
            val effects = record(vm.effect)
            settle()

            assertTrue(vm.uiState.value.isMockLocationBlocked)
            assertTrue("a fabricated position is never sent", repository.locationReportCalls.isEmpty())
            assertTrue(vm.uiState.value.isLocked)
            assertTrue("the student still needs a way to hand in what they had", vm.uiState.value.canFinish)
            assertEquals(1, effects.filterIsInstance<ExamRunnerEffect.ShowIntegrityBlocked>().size)
        }

    @Test
    fun `a simulated fix on an ordinary exam is reported like any other position`() =
        harness.runnerTest {
            repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
            harness.locationAnswer = { AssessmentLocation(-0.5, 117.1, isMock = true) }
            val vm = harness.started()
            settle()

            assertFalse(vm.uiState.value.isMockLocationBlocked)
            assertEquals(listOf(-0.5 to 117.1), repository.locationReportCalls)
        }


    @Test
    fun `an exam that does not require location never looks one up or reports one`() =
        harness.runnerTest {
            repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = false)) }
            harness.locationAnswer = { AssessmentLocation(-0.5, 117.1) }
            harness.started()
            settle()

            coVerify(exactly = 0) { harness.locationService.getCurrentLocation(any()) }
            assertTrue(repository.locationReportCalls.isEmpty())
        }

    /** Settings that never arrive may belong to a location-required exam; Core drops a report it does not want. */
    @Test
    fun `a failed settings fetch still reports the position`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Error("Masalah koneksi internet") }
        harness.locationAnswer = { AssessmentLocation(-0.5, 117.1) }
        harness.started()
        settle()

        assertEquals(listOf(-0.5 to 117.1), repository.locationReportCalls)
    }

    @Test
    fun `no fix at all simply skips the tick`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
        harness.locationAnswer = { null }
        harness.started()
        settle()
        settleAfter(300_000)

        assertTrue(repository.locationReportCalls.isEmpty())
    }

    @Test
    fun `a live position is re-reported every five minutes`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(requireLocation = true)) }
        harness.locationAnswer = { AssessmentLocation(-0.5, 117.1) }
        harness.started()
        settle()

        assertEquals(1, repository.locationReportCalls.size)

        settleAfter(300_000)
        assertEquals(2, repository.locationReportCalls.size)

        settleAfter(300_000)
        assertEquals(3, repository.locationReportCalls.size)
    }

    /** An IN_PROGRESS attempt with a fix to report, already loaded. */
    private fun TestScope.loadedRunner(): ExamRunnerViewModel {
        harness.locationAnswer = { AssessmentLocation(latitude = -0.5, longitude = 117.1) }
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(questions = listOf(question(id = "q-1"))))
        }
        val vm = harness.started()
        settle()
        return vm
    }

    /** [loadedRunner] on an exam that enforces integrity, so the lockdown is in force. */
    private fun TestScope.integrityRunner(): ExamRunnerViewModel {
        repository.examDetailAnswer = {
            Resource.Success(examDetail(enforceIntegrity = true, requireLocation = true))
        }
        return loadedRunner().also { assertTrue(it.uiState.value.integrityActive) }
    }

    private fun debugging(vararg on: DebugSetting) = ExamIntegrityFinding(
        ExamIntegritySignal.DEBUGGING,
        detail = on.joinToString(",") { it.key },
        debugSettings = on.toSet(),
    )

    // A leave that counted nothing leaves the back-out's cost as the dialog showed it.
    private fun uncounted() = appSwitchResult(appSwitchCount = 0, remainingWarnings = 3)
}
