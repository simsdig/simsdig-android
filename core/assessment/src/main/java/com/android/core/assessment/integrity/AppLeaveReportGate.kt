package com.android.core.assessment.integrity

import android.os.SystemClock

/**
 * One app-switch report per leave (AND-59). A single "leave the app" can fire ON_STOP more than
 * once — a permission dialog, the recents screen, a split-screen flip — and each would otherwise
 * cost the student a warning. A report opens only while the student is back in the app since the
 * last one, and never within [windowMs] of it.
 *
 * [now] defaults to `SystemClock.elapsedRealtime()`, called at each use, so a test that mocks that
 * static drives this gate without injecting anything.
 */
class AppLeaveReportGate(
    private val now: () -> Long = { SystemClock.elapsedRealtime() },
    private val windowMs: Long = DEFAULT_WINDOW_MS,
) {
    private var awaitingReturn = false
    private var lastReportAtMs = 0L

    /** True when this leave should be reported; the gate then stays shut until [onReturn]. */
    fun tryOpen(): Boolean {
        val at = now()
        if (awaitingReturn || at - lastReportAtMs < windowMs) return false
        awaitingReturn = true
        lastReportAtMs = at
        return true
    }

    /** The student is back in the app: the next leave may be reported again. */
    fun onReturn() {
        awaitingReturn = false
    }

    companion object {
        /** Two reports this close together are one leave dispatched twice, not two departures.
         *  Short enough that a student genuinely leaving twice in a row is still caught the second
         *  time, and erring towards under-reporting is the right way to err with a counter that
         *  locks someone out of their attempt. */
        const val DEFAULT_WINDOW_MS = 1500L
    }
}
