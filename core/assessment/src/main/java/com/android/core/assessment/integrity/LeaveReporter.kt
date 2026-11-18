package com.android.core.assessment.integrity

import com.android.core.assessment.model.AppSwitchResult
import com.android.core.common.Resource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Sends and orders an attempt's two leave reports (SG-273): a leave of the app, seen as ON_STOP, and a
 * confirmed back-out, which lifts the lockdown and so is reported before the screen goes (see [BackOutCost]).
 * One report is in flight at a time. A leave of the app meanwhile is held and sent once it settles, and
 * a back-out confirmed meanwhile waits for it, so neither is lost to the other. A leave that failed to send
 * is sent again every [RESEND_INTERVAL_MS] for as long as the host reports leaves.
 *
 * [noun] is "kuis" or "ujian", for the messages.
 */
class LeaveReporter(
    private val scope: CoroutineScope,
    private val noun: String,
    private val host: Host,
    private val gate: AppLeaveReportGate = AppLeaveReportGate(),
    private val newReportId: () -> String = { UUID.randomUUID().toString() },
) {

    interface Host {
        /** The attempt is still being answered, so a leave of the app is reported. */
        val reportsLeaves: Boolean

        /**
         * Handed in, locked or gone for good. Only then is a leave that failed to send dropped: a pause in
         * answering (a block, a reload, a submit that may fail) keeps it for when answering resumes (SG-480).
         */
        val attemptOver: Boolean

        /** Backing out costs a warning and is reported first; otherwise the screen just goes. */
        val backOutCounts: Boolean

        /** Popping the screen would cancel the submit and leave the attempt open. */
        val isSubmitting: Boolean

        val appSwitchCount: Int

        /** What the leave dialog says a back-out costs right now. */
        val backOutCost: BackOutCost

        suspend fun sendReport(reportId: String): Resource<AppSwitchResult>

        fun onCountChanged(count: Int)

        fun onLocked()

        /** A failure the host routes on itself (an exam attempt that is gone); true when it did. */
        fun onReportFailed(error: Resource.Error<AppSwitchResult>): Boolean = false

        fun showWarning(message: String)

        fun showLeaveFailed(message: String)

        /** The cost the student confirmed while their back-out is under way, null once it is not. */
        fun onLeavingChanged(confirmedCost: BackOutCost?)

        /** The back-out waited behind a leave that changed its cost, so the student is asked again. */
        fun confirmLeaveAgain()

        fun leaveScreen()

        fun requestLockTask()
    }

    // A report that settles while the student is still away leaves re-pinning to their return.
    private var isInForeground = true

    // Popping the screen dispatches ON_STOP, which is not a leave of the app.
    private var leavingScreen = false

    private var isReportingLeave = false
    private var isReportingBackOut = false
    private var missedLeave = false
    private var leaveAfterReport = false
    private var confirmedCost: BackOutCost? = null

    // Kept until a back-out goes through: a retry after a reply that never arrived resends the same report,
    // which Core counts once (SG-307).
    private var backOutReportId: String? = null

    private val unsentLeaveIds = mutableListOf<String>()

    private var resendTick: Job? = null

    // The leave report in flight is a resend the student did not come back for, so it settles without asking
    // for the pin again: offline, the tick would otherwise prompt every 30 seconds (SG-480).
    private var quietResend = false

    // Reported once per leave: the gate drops a repeated ON_STOP. An activity recreation's stop never gets
    // here (SG-30, AppLeaveObserver).
    fun onAppBackgrounded() {
        isInForeground = false
        if (leavingScreen || !host.reportsLeaves || !gate.tryOpen()) return
        if (isReportingLeave || isReportingBackOut) missedLeave = true else reportLeave()
    }

    // An overlay such as Gemini opens over an unpinned app without stopping it (SG-514).
    fun onLeftInFront() {
        if (leavingScreen || !host.reportsLeaves || !gate.tryOpen()) return
        if (isReportingLeave || isReportingBackOut) missedLeave = true else reportLeave()
    }

    fun onBackInFront() {
        gate.onReturn()
    }

    // No re-pin while a report is in flight: it may yet lock the attempt, or the student is leaving.
    fun onAppForegrounded() {
        isInForeground = true
        gate.onReturn()
        quietResend = false
        if (isReportingLeave || isReportingBackOut) return
        if (!tryResendUnsentLeaves(quiet = false)) host.requestLockTask()
    }

    /** At once, for the host's own moments a leave may get through: a saved answer, a block lifted. */
    fun resendUnsentLeaves() {
        tryResendUnsentLeaves(quiet = true)
    }

    private fun tryResendUnsentLeaves(quiet: Boolean): Boolean {
        if (unsentLeaveIds.isEmpty() || leavingScreen || isReportingLeave || isReportingBackOut) return false
        if (!host.reportsLeaves) return false
        reportLeave(newLeave = false, quiet = quiet)
        return true
    }

    fun leave() {
        if (leavingScreen || host.isSubmitting || isReportingBackOut || leaveAfterReport) return
        if (!host.backOutCounts) {
            leaveScreen()
            return
        }

        val cost = host.backOutCost
        confirmedCost = cost
        host.onLeavingChanged(cost)
        if (isReportingLeave) {
            leaveAfterReport = true
            return
        }

        isReportingBackOut = true
        val reportId = backOutReportId ?: newReportId().also { backOutReportId = it }
        scope.launch {
            var mayGo = false
            try {
                mayGo = sendBackOut(reportId)
            } finally {
                isReportingBackOut = false
                if (mayGo) backOutReportId = null
                // A submit started meanwhile (the timer ran out) must finish, not be popped away.
                if (mayGo && !host.isSubmitting) {
                    leaveScreen()
                } else {
                    host.onLeavingChanged(null)
                    settle()
                }
            }
        }
    }

    private fun reportLeave(newLeave: Boolean = true, quiet: Boolean = false) {
        isReportingLeave = true
        quietResend = quiet
        val reportIds = unsentLeaveIds.toList() + listOfNotNull(if (newLeave) newReportId() else null)
        unsentLeaveIds.clear()
        scope.launch {
            try {
                for ((index, reportId) in reportIds.withIndex()) {
                    if (!sendLeave(reportId)) {
                        unsentLeaveIds += reportIds.drop(index)
                        break
                    }
                }
            } finally {
                isReportingLeave = false
                val repin = !quietResend
                quietResend = false
                if (leaveAfterReport) resumeLeave() else settle(repin)
                armResendTick()
            }
        }
    }

    // Otherwise an unsent leave waits for the student's return or the host's next save (SG-480). Armed by
    // the failure itself and left alone while it runs, so a resend in between never postpones the next tick.
    // A tick that finds answering paused ends it, and the leave then waits for a resend the host asks for. A
    // submit in flight neither ends it nor keeps it from starting: the submit may fail and leave the attempt open.
    private fun armResendTick() {
        if (resendTick?.isActive == true || unsentLeaveIds.isEmpty() || leavingScreen) return
        if (!host.reportsLeaves && !host.isSubmitting) return
        resendTick = scope.launch {
            while (true) {
                delay(RESEND_INTERVAL_MS)
                when {
                    unsentLeaveIds.isEmpty() -> break
                    host.reportsLeaves -> tryResendUnsentLeaves(quiet = true)
                    host.attemptOver -> {
                        unsentLeaveIds.clear()
                        break
                    }
                    !host.isSubmitting -> break
                }
            }
        }
    }

    private suspend fun sendLeave(reportId: String): Boolean {
        when (val result = host.sendReport(reportId)) {
            is Resource.Success -> {
                val data = result.data ?: return true
                val previousCount = host.appSwitchCount
                host.onCountChanged(data.appSwitchCount)
                when {
                    data.locked -> host.onLocked()
                    data.appSwitchCount != previousCount ->
                        host.showWarning(appSwitchWarningText(noun, data.remainingWarnings))
                }
                return true
            }

            is Resource.Error -> return host.onReportFailed(result) || result.isRefused

            else -> return true
        }
    }

    // The screen goes once the back-out is counted, or Core refused it (a closed attempt, a dead session),
    // which is not the student's doing. Any other failure keeps them on the attempt.
    private suspend fun sendBackOut(reportId: String): Boolean {
        when (val result = host.sendReport(reportId)) {
            is Resource.Success -> {
                val data = result.data ?: return true
                host.onCountChanged(data.appSwitchCount)
                if (!data.locked) return true
                host.onLocked()
                return false
            }

            is Resource.Error -> {
                if (host.onReportFailed(result)) return false
                if (result.isRefused) return true
                host.showLeaveFailed(backOutFailedMessage(noun, result.isOffline))
                return false
            }

            else -> return true
        }
    }

    // A lock or a submit in the meantime keeps the student where that put them, and a leave that changed
    // the cost needs the student's word on the new one.
    private fun resumeLeave() {
        leaveAfterReport = false
        host.onLeavingChanged(null)
        when {
            !host.reportsLeaves || host.isSubmitting -> settle()
            host.backOutCost != confirmedCost -> {
                settle()
                host.confirmLeaveAgain()
            }
            else -> leave()
        }
    }

    // The gate already opened for the held leave, so it is sent without asking again.
    private fun settle(repin: Boolean = true) {
        when {
            !host.reportsLeaves -> {
                missedLeave = false
                if (host.attemptOver) {
                    unsentLeaveIds.clear()
                    resendTick?.cancel()
                }
            }
            missedLeave -> {
                missedLeave = false
                reportLeave()
            }
            isInForeground && repin -> host.requestLockTask()
        }
    }

    // onLeavingChanged keeps the confirmed cost so the dialog holds its text until the screen is gone.
    private fun leaveScreen() {
        leavingScreen = true
        resendTick?.cancel()
        host.leaveScreen()
    }

    companion object {
        const val RESEND_INTERVAL_MS = 30_000L
    }
}
