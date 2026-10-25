package com.android.core.assessment.integrity

import android.os.SystemClock

/**
 * One app-switch report per leave (AND-59): a single leave can fire ON_STOP more than once, and each
 * would cost a warning. [now] is read at each use so a test can mock `SystemClock.elapsedRealtime()`.
 */
class AppLeaveReportGate(
    private val now: () -> Long = { SystemClock.elapsedRealtime() },
    private val windowMs: Long = DEFAULT_WINDOW_MS,
) {
    private var awaitingReturn = false
    private var lastReportAtMs = 0L

    fun tryOpen(): Boolean {
        val at = now()
        if (awaitingReturn || at - lastReportAtMs < windowMs) return false
        awaitingReturn = true
        lastReportAtMs = at
        return true
    }

    fun onReturn() {
        awaitingReturn = false
    }

    companion object {
        /** Short on purpose: under-reporting is the safer error for a counter that locks an attempt. */
        const val DEFAULT_WINDOW_MS = 1500L
    }
}
