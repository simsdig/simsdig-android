package com.android.feature.cbt.ui.examrunner

import com.android.core.common.Resource
import com.android.feature.cbt.ExamRunnerHarness
import com.android.feature.cbt.appSwitchResult
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.DebugSetting
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import com.android.feature.cbt.errorBody
import com.android.feature.cbt.examDetail
import com.android.feature.cbt.runnerTest
import com.android.feature.cbt.settle
import com.android.feature.cbt.settleAfter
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The resend of a leave that failed to send (SG-480), seen from the runner.
 *
 * A student who leaves the app offline, comes back and then answers nothing has no return and no
 * saved answer left to carry the leave. `LeaveReporter` sends it again on its own 30-second tick
 * while the attempt is live (`LeaveReporterResendTest` pins the tick itself). What is pinned here is
 * that the runner's live state is what starts and ends it, and that an integrity lift resends at
 * once without moving the tick.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamRunnerLeaveResendTest {

    private val harness = ExamRunnerHarness()
    private val repository = harness.repository

    private var online = false

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        repository.appSwitchAnswer = {
            if (online) Resource.Success(appSwitchResult())
            else Resource.Error(CbtErrors.CONNECTION_ERROR, isOffline = true)
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a leave that failed to send is resent within thirty seconds without an answer being saved`() =
        harness.runnerTest {
            val vm = loadedRunner()
            leaveWhileOffline(vm)
            online = true

            settleAfter(29_999)
            assertEquals("nothing goes out before the interval", 2, repository.appSwitchCalls.size)

            settleAfter(1)
            assertEquals(3, repository.appSwitchCalls.size)
            assertEquals("the resend carries the leave's own id", 1, repository.appSwitchReportIds.distinct().size)
            assertEquals(1, vm.uiState.value.appSwitchCount)
            assertTrue("no saved answer carried it", repository.saveCalls.isEmpty())
        }

    @Test
    fun `a leave still unsent is tried again on every tick until it gets through, then never again`() =
        harness.runnerTest {
            val vm = loadedRunner()
            leaveWhileOffline(vm)

            settleAfter(30_000)
            assertEquals(3, repository.appSwitchCalls.size)
            settleAfter(30_000)
            assertEquals(4, repository.appSwitchCalls.size)

            online = true
            settleAfter(30_000)
            assertEquals(5, repository.appSwitchCalls.size)

            settleAfter(120_000)
            assertEquals("a leave that got through is not sent again", 5, repository.appSwitchCalls.size)
            assertEquals(1, repository.appSwitchReportIds.distinct().size)
            assertEquals(1, vm.uiState.value.appSwitchCount)
        }

    @Test
    fun `a live exam with no leave waiting sends nothing on its own`() = harness.runnerTest {
        loadedRunner()

        settleAfter(600_000)

        assertTrue(repository.appSwitchCalls.isEmpty())
    }

    @Test
    fun `no leave is resent once the exam is handed in`() = harness.runnerTest {
        val vm = loadedRunner()
        leaveWhileOffline(vm)

        vm.submit()
        settle()
        assertTrue(vm.uiState.value.isSubmitted)
        online = true
        settleAfter(120_000)

        assertEquals(2, repository.appSwitchCalls.size)
    }

    @Test
    fun `no leave is resent once the attempt is gone`() = harness.runnerTest {
        repository.integrityViolationAnswer = {
            Resource.Error(CbtErrors.integrityViolationErrorMessage(404, errorBody(CbtErrors.ATTEMPT_GONE_CODE)))
        }
        val vm = loadedRunner()
        leaveWhileOffline(vm)

        vm.onScreenRecordingDetected()
        settle()
        assertTrue(vm.uiState.value.attemptUnreachable)
        online = true
        settleAfter(120_000)

        assertEquals(2, repository.appSwitchCalls.size)
    }

    @Test
    fun `the resend stops at an integrity block and the leave goes out as soon as the block lifts`() =
        harness.runnerTest {
            repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
            val vm = loadedRunner()
            leaveWhileOffline(vm)

            harness.integritySignals.tryEmit(listOf(usbDebugging()))
            settle()
            assertTrue(vm.uiState.value.isLocked)
            online = true
            settleAfter(120_000)
            assertEquals("nothing is resent while answering is stopped", 2, repository.appSwitchCalls.size)

            harness.integritySignals.tryEmit(emptyList())
            settle()

            assertFalse(vm.uiState.value.isLocked)
            assertEquals(3, repository.appSwitchCalls.size)
            assertEquals(1, repository.appSwitchReportIds.distinct().size)
            assertEquals(1, vm.uiState.value.appSwitchCount)
        }

    /** A debugging setting flipped on and off between ticks must not keep pushing the resend back. */
    @Test
    fun `a block lifted between ticks does not postpone the next tick`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        val vm = loadedRunner()
        leaveWhileOffline(vm)

        settleAfter(10_000)
        harness.integritySignals.tryEmit(listOf(usbDebugging()))
        settle()
        settleAfter(5_000)
        harness.integritySignals.tryEmit(emptyList())
        settle()
        assertFalse(vm.uiState.value.isLocked)
        assertEquals("the lift resends at once, still offline", 3, repository.appSwitchCalls.size)

        online = true
        settleAfter(15_000)

        assertEquals("the tick armed by the first failure still lands at 30 seconds", 4, repository.appSwitchCalls.size)
        assertEquals(1, vm.uiState.value.appSwitchCount)
    }

    /** A reload is not live, so the tick ends at it; the reload itself has to start the resend again. */
    @Test
    fun `a leave still unsent goes out after a reload that outlasted a tick`() = harness.runnerTest {
        val vm = loadedRunner()
        leaveWhileOffline(vm)

        repository.attemptInFlight = CompletableDeferred()
        vm.retry()
        settle()
        assertFalse(vm.uiState.value.isLive)
        settleAfter(60_000)
        assertEquals("nothing goes out while the attempt reloads", 2, repository.appSwitchCalls.size)

        repository.attemptInFlight!!.complete(Unit)
        settle()
        assertTrue(vm.uiState.value.isLive)
        assertEquals("the reload resends at once, still offline", 3, repository.appSwitchCalls.size)

        online = true
        settleAfter(30_000)

        assertEquals(4, repository.appSwitchCalls.size)
        assertEquals(1, repository.appSwitchReportIds.distinct().size)
        assertEquals(1, vm.uiState.value.appSwitchCount)
        assertTrue("no saved answer carried it", repository.saveCalls.isEmpty())
    }

    // ---- a resend that settles while answering is only paused keeps the leave -------------------------

    @Test
    fun `a leave whose resend settles during an integrity block goes out when the block lifts`() =
        harness.runnerTest {
            repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
            val vm = loadedRunner()
            leaveWhileOffline(vm)
            repository.appSwitchInFlight = CompletableDeferred()
            settleAfter(30_000)
            assertEquals(3, repository.appSwitchCalls.size)

            harness.integritySignals.tryEmit(listOf(usbDebugging()))
            settle()
            assertTrue(vm.uiState.value.isLocked)
            repository.appSwitchInFlight!!.complete(Unit)
            settle()
            online = true
            harness.integritySignals.tryEmit(emptyList())
            settle()

            assertEquals(4, repository.appSwitchCalls.size)
            assertEquals(1, repository.appSwitchReportIds.distinct().size)
            assertEquals(1, vm.uiState.value.appSwitchCount)
        }

    @Test
    fun `a leave whose resend settles during a reload goes out once the reload succeeds`() =
        harness.runnerTest {
            val vm = loadedRunner()
            leaveWhileOffline(vm)
            repository.appSwitchInFlight = CompletableDeferred()
            settleAfter(30_000)

            repository.attemptInFlight = CompletableDeferred()
            vm.retry()
            settle()
            assertFalse(vm.uiState.value.isLive)
            repository.appSwitchInFlight!!.complete(Unit)
            settle()
            online = true
            repository.attemptInFlight!!.complete(Unit)
            settle()

            assertEquals(4, repository.appSwitchCalls.size)
            assertEquals(1, repository.appSwitchReportIds.distinct().size)
            assertEquals(1, vm.uiState.value.appSwitchCount)
        }

    @Test
    fun `a leave whose resend settles during a submit that fails goes out on the next tick`() =
        harness.runnerTest {
            val vm = loadedRunner()
            leaveWhileOffline(vm)
            repository.appSwitchInFlight = CompletableDeferred()
            settleAfter(30_000)

            repository.submitInFlight = CompletableDeferred()
            repository.submitAnswer = { Resource.Error("Terjadi kesalahan server") }
            vm.submit()
            settle()
            assertTrue(vm.uiState.value.isSubmitting)
            repository.appSwitchInFlight!!.complete(Unit)
            settle()
            repository.submitInFlight!!.complete(Unit)
            settle()
            assertTrue(vm.uiState.value.isLive)
            online = true
            settleAfter(30_000)

            assertEquals(4, repository.appSwitchCalls.size)
            assertEquals(1, repository.appSwitchReportIds.distinct().size)
            assertTrue("no saved answer carried it", repository.saveCalls.isEmpty())
        }

    @Test
    fun `a leave that fails during a submit that then fails goes out on the next tick`() = harness.runnerTest {
        val vm = loadedRunner()
        repository.appSwitchInFlight = CompletableDeferred()
        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        settle()

        repository.submitInFlight = CompletableDeferred()
        repository.submitAnswer = { Resource.Error("Terjadi kesalahan server") }
        vm.submit()
        settle()
        assertTrue(vm.uiState.value.isSubmitting)
        repository.appSwitchInFlight!!.complete(Unit)
        settle()
        repository.submitInFlight!!.complete(Unit)
        settle()
        assertTrue(vm.uiState.value.isLive)
        online = true
        settleAfter(30_000)

        assertEquals(2, repository.appSwitchCalls.size)
        assertEquals(1, repository.appSwitchReportIds.distinct().size)
        assertEquals(1, vm.uiState.value.appSwitchCount)
        assertTrue("no saved answer carried it", repository.saveCalls.isEmpty())
    }

    @Test
    fun `offline resends while the student is in the exam never ask for the pin again`() = harness.runnerTest {
        repository.examDetailAnswer = { Resource.Success(examDetail(enforceIntegrity = true)) }
        val vm = loadedRunner()
        leaveWhileOffline(vm)
        assertEquals("the return asks once, as before", 1, vm.uiState.value.lockTaskRequest)

        settleAfter(90_000)

        assertEquals(5, repository.appSwitchCalls.size)
        assertEquals(1, vm.uiState.value.lockTaskRequest)
    }

    private fun TestScope.loadedRunner(): ExamRunnerViewModel {
        val vm = harness.started()
        settle()
        return vm
    }

    /** The leave and the resend on return both go out offline, so one leave waits unsent. */
    private fun TestScope.leaveWhileOffline(vm: ExamRunnerViewModel) {
        vm.onAppBackgrounded()
        settle()
        vm.onAppForegrounded()
        settle()
        assertEquals(2, repository.appSwitchCalls.size)
        assertEquals(0, vm.uiState.value.appSwitchCount)
    }

    private fun usbDebugging() = ExamIntegrityFinding(
        ExamIntegritySignal.DEBUGGING,
        detail = DebugSetting.USB_DEBUGGING.key,
        debugSettings = setOf(DebugSetting.USB_DEBUGGING),
    )
}
