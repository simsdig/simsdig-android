package com.android.core.assessment.integrity

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Orders an attempt's two leave reports (SG-273): a leave of the app, seen as ON_STOP, and a confirmed
 * back-out, which lifts the lockdown and so is reported before the screen goes (see [BackOutCost]).
 * One report is in flight at a time. A leave of the app meanwhile is held and sent once it settles, and
 * a back-out confirmed meanwhile waits for it, so neither is lost to the other.
 */
class LeaveReporter(
    private val scope: CoroutineScope,
    private val host: Host,
    private val gate: AppLeaveReportGate = AppLeaveReportGate(),
) {

    interface Host {
        /** The attempt is still being answered, so a leave of the app is reported. */
        val reportsLeaves: Boolean

        /** Backing out costs a warning and is reported first; otherwise the screen just goes. */
        val backOutCounts: Boolean

        /** Popping the screen would cancel the submit and leave the attempt open. */
        val isSubmitting: Boolean

        /** Sends one leave report and acts on its answer (a warning, a lock). */
        suspend fun reportLeave()

        /**
         * Sends the back-out's report and acts on its answer. True when the screen may go; false keeps the
         * student, after the host has said why or routed them on (a lock, a closed attempt).
         */
        suspend fun reportBackOut(): Boolean

        fun onLeavingChanged(leaving: Boolean)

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
        if (!isReportingLeave && !isReportingBackOut) host.requestLockTask()
    }

    fun leave() {
        if (leavingScreen || host.isSubmitting || isReportingBackOut || leaveAfterReport) return
        if (!host.backOutCounts) {
            leaveScreen()
            return
        }

        host.onLeavingChanged(true)
        if (isReportingLeave) {
            leaveAfterReport = true
            return
        }

        isReportingBackOut = true
        scope.launch {
            var mayGo = false
            try {
                mayGo = host.reportBackOut()
            } finally {
                isReportingBackOut = false
                // A submit started meanwhile (the timer ran out) must finish, not be popped away.
                if (mayGo && !host.isSubmitting) {
                    leaveScreen()
                } else {
                    host.onLeavingChanged(false)
                    settle()
                }
            }
        }
    }

    private fun reportLeave() {
        isReportingLeave = true
        scope.launch {
            try {
                host.reportLeave()
            } finally {
                isReportingLeave = false
                if (leaveAfterReport) resumeLeave() else settle()
            }
        }
    }

    // A lock or a submit in the meantime keeps the student where that put them.
    private fun resumeLeave() {
        leaveAfterReport = false
        host.onLeavingChanged(false)
        if (host.reportsLeaves && !host.isSubmitting) leave() else settle()
    }

    // The gate already opened for the held leave, so it is sent without asking again.
    private fun settle() {
        when {
            !host.reportsLeaves -> missedLeave = false
            missedLeave -> {
                missedLeave = false
                reportLeave()
            }
            isInForeground -> host.requestLockTask()
        }
    }

    // onLeavingChanged stays true so the dialog holds its text until the screen is gone.
    private fun leaveScreen() {
        leavingScreen = true
        host.leaveScreen()
    }
}
