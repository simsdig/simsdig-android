package com.android.core.assessment.integrity

import com.android.core.assessment.model.AppSwitchResult
import com.android.core.common.Resource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The resend tick for a leave that failed to send (SG-480), shared by the exam runner and a strict quiz.
 *
 * A student who leaves offline, comes back and answers nothing gives the host no saved answer to carry
 * the leave, so the reporter sends it again on its own fixed tick for as long as the host reports
 * leaves. The reporter runs in `backgroundScope`, which the test cancels at its end, so a tick still
 * armed never keeps `runTest` waiting.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LeaveReporterResendTest {

    private val host = FakeHost()
    private val interval = LeaveReporter.RESEND_INTERVAL_MS

    @Test
    fun `a leave that failed to send is sent again on the next tick under its own id`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)
        host.online = true

        advanceTimeBy(interval - 1)
        runCurrent()
        assertEquals("nothing goes out before the tick", 2, host.reportIds.size)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(3, host.reportIds.size)
        assertEquals(1, host.reportIds.distinct().size)
        assertEquals(1, host.appSwitchCount)
    }

    @Test
    fun `the tick keeps trying until the leave gets through, and then stops`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)

        advanceTimeBy(interval)
        runCurrent()
        assertEquals(3, host.reportIds.size)
        advanceTimeBy(interval)
        runCurrent()
        assertEquals(4, host.reportIds.size)

        host.online = true
        advanceTimeBy(interval)
        runCurrent()
        assertEquals(5, host.reportIds.size)

        advanceTimeBy(10 * interval)
        runCurrent()
        assertEquals("a leave that got through is not sent again", 5, host.reportIds.size)
    }

    @Test
    fun `a leave that got through arms no tick`() = runTest {
        host.online = true
        val reporter = reporter()

        reporter.onAppBackgrounded()
        runCurrent()
        advanceTimeBy(20 * interval)
        runCurrent()

        assertEquals(1, host.reportIds.size)
    }

    @Test
    fun `a leave Core refused is not tried again`() = runTest {
        host.refuse = true
        val reporter = reporter()

        reporter.onAppBackgrounded()
        runCurrent()
        advanceTimeBy(20 * interval)
        runCurrent()

        assertEquals(1, host.reportIds.size)
    }

    @Test
    fun `the tick ends with reporting, and the leave waits for a resend the host asks for`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)

        host.reportsLeaves = false
        host.online = true
        advanceTimeBy(4 * interval)
        runCurrent()
        assertEquals("nothing is sent once the attempt is not being answered", 2, host.reportIds.size)

        host.reportsLeaves = true
        advanceTimeBy(4 * interval)
        runCurrent()
        assertEquals("the tick ended with reporting and is not running again", 2, host.reportIds.size)

        reporter.resendUnsentLeaves()
        runCurrent()
        assertEquals(3, host.reportIds.size)
        assertEquals(1, host.reportIds.distinct().size)
    }

    @Test
    fun `a submit in flight at a tick keeps the tick for when the submit fails`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)

        host.reportsLeaves = false
        host.isSubmitting = true
        advanceTimeBy(interval)
        runCurrent()
        assertEquals(2, host.reportIds.size)

        host.reportsLeaves = true
        host.isSubmitting = false
        host.online = true
        advanceTimeBy(interval)
        runCurrent()
        assertEquals(3, host.reportIds.size)
    }

    /** A host's own resend, such as one when an integrity block lifts, must not push the tick back. */
    @Test
    fun `a resend between ticks does not postpone the next tick`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)

        advanceTimeBy(interval * 2 / 3)
        reporter.resendUnsentLeaves()
        runCurrent()
        assertEquals(3, host.reportIds.size)

        host.online = true
        advanceTimeBy(interval - interval * 2 / 3)
        runCurrent()
        assertEquals("the tick keeps the cadence it started with", 4, host.reportIds.size)
    }

    /** Offline, the tick would otherwise put the system's pin confirmation up every 30 seconds. */
    @Test
    fun `a resend from the tick or from the host never asks for the pin again`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)
        assertEquals("the return itself asks once, as before", 1, host.lockTaskRequests)

        advanceTimeBy(3 * interval)
        runCurrent()
        reporter.resendUnsentLeaves()
        runCurrent()
        host.online = true
        advanceTimeBy(interval)
        runCurrent()

        assertEquals("three ticks and the host's resend offline, then one tick online", 7, host.reportIds.size)
        assertEquals(1, host.lockTaskRequests)
    }

    @Test
    fun `a return while a quiet resend is in flight asks for the pin once it settles`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)
        val inFlight = CompletableDeferred<Unit>()
        host.inFlight = inFlight

        advanceTimeBy(interval)
        runCurrent()
        assertEquals(3, host.reportIds.size)
        // The stop and start of an overview peek inside the coalescing window: a return, not a new leave.
        reporter.onAppBackgrounded()
        reporter.onAppForegrounded()
        assertEquals("nothing is asked while the report is in flight", 1, host.lockTaskRequests)

        inFlight.complete(Unit)
        runCurrent()

        assertEquals(3, host.reportIds.size)
        assertEquals(2, host.lockTaskRequests)
    }

    /** A block, a reload or a submit in flight pauses answering; the leave is kept for when it resumes. */
    @Test
    fun `a leave whose resend settles while answering is paused is still sent once it resumes`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)
        val inFlight = CompletableDeferred<Unit>()
        host.inFlight = inFlight
        advanceTimeBy(interval)
        runCurrent()

        host.reportsLeaves = false
        inFlight.complete(Unit)
        runCurrent()
        host.reportsLeaves = true
        host.online = true
        reporter.resendUnsentLeaves()
        runCurrent()

        assertEquals(4, host.reportIds.size)
        assertEquals(1, host.reportIds.distinct().size)
        assertEquals(1, host.appSwitchCount)
    }

    @Test
    fun `a leave that fails while a submit is in flight is sent on the tick once the submit fails`() = runTest {
        val reporter = reporter()
        val inFlight = CompletableDeferred<Unit>()
        host.inFlight = inFlight
        reporter.onAppBackgrounded()
        runCurrent()
        reporter.onAppForegrounded()

        host.reportsLeaves = false
        host.isSubmitting = true
        inFlight.complete(Unit)
        runCurrent()
        host.reportsLeaves = true
        host.isSubmitting = false
        host.online = true
        advanceTimeBy(interval)
        runCurrent()

        assertEquals(2, host.reportIds.size)
        assertEquals(1, host.reportIds.distinct().size)
        assertEquals(1, host.appSwitchCount)
    }

    @Test
    fun `a leave whose resend settles once the attempt is over is dropped`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)
        val inFlight = CompletableDeferred<Unit>()
        host.inFlight = inFlight
        advanceTimeBy(interval)
        runCurrent()

        host.reportsLeaves = false
        host.attemptOver = true
        inFlight.complete(Unit)
        runCurrent()
        host.reportsLeaves = true
        host.online = true
        reporter.resendUnsentLeaves()
        advanceTimeBy(4 * interval)
        runCurrent()

        assertEquals(3, host.reportIds.size)
    }

    @Test
    fun `a tick that finds the attempt over drops the leave and ends`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)

        host.reportsLeaves = false
        host.attemptOver = true
        advanceTimeBy(interval)
        runCurrent()
        host.reportsLeaves = true
        host.online = true
        reporter.resendUnsentLeaves()
        advanceTimeBy(4 * interval)
        runCurrent()

        assertEquals(2, host.reportIds.size)
    }

    @Test
    fun `no leave goes out once the student has backed out`() = runTest {
        val reporter = reporter()
        leaveAndReturnOffline(reporter)
        host.online = true

        reporter.leave()
        runCurrent()
        assertEquals("the back-out went through", 1, host.screensLeft)
        advanceTimeBy(4 * interval)
        runCurrent()
        reporter.resendUnsentLeaves()
        runCurrent()

        assertEquals("the leave, its resend on return and the back-out", 3, host.reportIds.size)
    }

    private fun TestScope.reporter() = LeaveReporter(
        scope = backgroundScope,
        noun = "ujian",
        host = host,
        gate = AppLeaveReportGate(now = { 10_000L }),
    )

    /** The leave and the resend on return both fail, so one leave waits unsent. */
    private fun TestScope.leaveAndReturnOffline(reporter: LeaveReporter) {
        reporter.onAppBackgrounded()
        runCurrent()
        reporter.onAppForegrounded()
        runCurrent()
        assertEquals(2, host.reportIds.size)
        assertEquals(0, host.appSwitchCount)
    }

    private class FakeHost : LeaveReporter.Host {
        var online = false
        var refuse = false
        var inFlight: CompletableDeferred<Unit>? = null
        var lockTaskRequests = 0
        var screensLeft = 0
        val reportIds = mutableListOf<String>()

        override var reportsLeaves = true
        override var attemptOver = false
        override val backOutCounts = true
        override var isSubmitting = false
        override var appSwitchCount = 0
        override val backOutCost: BackOutCost get() = BackOutCost.of(true, 3, appSwitchCount)

        override suspend fun sendReport(reportId: String): Resource<AppSwitchResult> {
            reportIds += reportId
            inFlight?.await()
            return when {
                refuse -> Resource.Error("Ujian ini sudah tidak menerima perubahan jawaban.", isRefused = true)
                online -> Resource.Success(AppSwitchResult(appSwitchCount = 1, remainingWarnings = 2, locked = false))
                else -> Resource.Error("Masalah koneksi internet", isOffline = true)
            }
        }

        override fun onCountChanged(count: Int) {
            appSwitchCount = count
        }

        override fun onLocked() = Unit
        override fun showWarning(message: String) = Unit
        override fun showLeaveFailed(message: String) = Unit
        override fun onLeavingChanged(confirmedCost: BackOutCost?) = Unit
        override fun confirmLeaveAgain() = Unit
        override fun leaveScreen() {
            screensLeft++
        }
        override fun requestLockTask() {
            lockTaskRequests++
        }
    }
}
