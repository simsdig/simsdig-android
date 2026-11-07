package com.android.core.assessment.integrity

import com.android.core.assessment.model.AppSwitchResult
import com.android.core.common.Resource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Sends and orders an attempt's two leave reports (SG-273): a leave of the app, seen as ON_STOP, and a
 * confirmed back-out, which lifts the lockdown and so is reported before the screen goes (see [BackOutCost]).
 * One report is in flight at a time. A leave of the app meanwhile is held and sent once it settles, and
 * a back-out confirmed meanwhile waits for it, so neither is lost to the other.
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

    // Reported once per leave: the gate drops a repeated ON_STOP. An activity recreation's stop never gets
    // here (SG-30, AppLeaveObserver).
    fun onAppBackgrounded() {
        isInForeground = false
        if (leavingScreen || !host.reportsLeaves || !gate.tryOpen()) return
        if (isReportingLeave || isReportingBackOut) missedLeave = true else reportLeave()
    }

    // No re-pin while a report is in flight: it may yet lock the attempt, or the student is leaving.
    fun onAppForegrounded() {
        isInForeground = true
        gate.onReturn()
        if (isReportingLeave || isReportingBackOut) return
        if (!tryResendUnsentLeaves()) host.requestLockTask()
    }

    fun resendUnsentLeaves() {
        tryResendUnsentLeaves()
    }

    private fun tryResendUnsentLeaves(): Boolean {
        if (unsentLeaveIds.isEmpty() || isReportingLeave || isReportingBackOut || !host.reportsLeaves) return false
        reportLeave(newLeave = false)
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

    private fun reportLeave(newLeave: Boolean = true) {
        isReportingLeave = true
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
                if (leaveAfterReport) resumeLeave() else settle()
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
    private fun settle() {
        when {
            !host.reportsLeaves -> {
                missedLeave = false
                unsentLeaveIds.clear()
            }
            missedLeave -> {
                missedLeave = false
                reportLeave()
            }
            isInForeground -> host.requestLockTask()
        }
    }

    // onLeavingChanged keeps the confirmed cost so the dialog holds its text until the screen is gone.
    private fun leaveScreen() {
        leavingScreen = true
        host.leaveScreen()
    }
}
