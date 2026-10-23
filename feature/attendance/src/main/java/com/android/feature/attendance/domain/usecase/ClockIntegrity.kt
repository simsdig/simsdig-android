package com.android.feature.attendance.domain.usecase

import kotlin.math.abs

/** [wallMillis] is user-settable; [elapsedMillis] is monotonic and restarts at boot; [bootCount] tells boots apart. */
data class ClockReading(
    val wallMillis: Long,
    val elapsedMillis: Long,
    val bootCount: Int?
)

/**
 * Detects a clock set back, tapped, then set forward before an offline punch is sent: the wall clock must advance
 * by the same amount as the monotonic one between two readings.
 */
object ClockIntegrity {

    /** Network time sync nudges the clock by seconds; a hand-set clock moves it by minutes. */
    const val MOVE_TOLERANCE_MILLIS = 2 * 60_000L

    const val SERVER_SKEW_TOLERANCE_MILLIS = 5 * 60_000L

    /** Across a reboot the monotonic clock restarted, so compare the boot time on the wall clock with [then]. */
    fun hasMoved(then: ClockReading, now: ClockReading): Boolean {
        val sameBoot = if (then.bootCount != null && now.bootCount != null) {
            then.bootCount == now.bootCount
        } else {
            now.elapsedMillis >= then.elapsedMillis
        }

        if (!sameBoot) {
            val bootWallMillis = now.wallMillis - now.elapsedMillis
            return bootWallMillis < then.wallMillis - MOVE_TOLERANCE_MILLIS
        }

        val expectedWallMillis = then.wallMillis + (now.elapsedMillis - then.elapsedMillis)
        return abs(now.wallMillis - expectedWallMillis) > MOVE_TOLERANCE_MILLIS
    }

    fun isSuspiciousAt(serverMillis: Long?, anchor: ClockReading?, now: ClockReading): Boolean {
        if (serverMillis == null || anchor == null) return false
        if (abs(anchor.wallMillis - serverMillis) > SERVER_SKEW_TOLERANCE_MILLIS) return true
        return hasMoved(anchor, now)
    }
}
