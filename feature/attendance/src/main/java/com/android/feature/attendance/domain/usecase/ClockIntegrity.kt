package com.android.feature.attendance.domain.usecase

import kotlin.math.abs

/**
 * Both of the phone's clocks at one moment.
 *
 * [wallMillis] is the clock the user can set (`System.currentTimeMillis`); [elapsedMillis] is the
 * monotonic one (`SystemClock.elapsedRealtime`), which nobody can move and which restarts from zero
 * at every boot. [bootCount] tells two boots apart; null when the platform would not say.
 */
data class ClockReading(
    val wallMillis: Long,
    val elapsedMillis: Long,
    val bootCount: Int?
)

/**
 * Whether the phone clock was changed by hand around a punch queued offline (KB SG-A-12 rule 86).
 *
 * A queued punch is sent with the phone's own time, and the server takes that time as the punch's.
 * The way to abuse it is to set the clock back, tap, and set it forward again before the network
 * returns. Neither step leaves a trace in the wall clock itself, but both open a gap between the wall
 * clock and the monotonic one — so the check is always the same: did the wall clock advance by the
 * same amount as the monotonic clock between two readings?
 *
 * Pure, so every rule is unit-tested; [com.android.feature.attendance.util.DeviceClock] takes the
 * readings.
 */
object ClockIntegrity {

    /**
     * How far the wall clock may drift from the monotonic one before it counts as moved. Network time
     * sync nudges it by seconds; a clock set by hand to game a punch moves it by minutes at least.
     */
    const val MOVE_TOLERANCE_MILLIS = 2 * 60_000L

    /**
     * How far the phone may disagree with the server before it counts as a changed clock. Wider than
     * [MOVE_TOLERANCE_MILLIS] because a phone with automatic time switched off drifts on its own, and
     * the server itself refuses an offline punch more than 5 minutes ahead of it.
     */
    const val SERVER_SKEW_TOLERANCE_MILLIS = 5 * 60_000L

    /**
     * Whether the wall clock moved relative to the monotonic one between [then] and [now].
     *
     * Across a reboot the monotonic clock restarted, so the gap cannot be measured. What can still be
     * said is when the phone booted, on its current wall clock — and a boot cannot predate a tap made
     * before it. A boot that appears to have happened before [then] means the clock was set back.
     */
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

    /**
     * Whether a tap made at [now] rests on a clock that cannot be trusted, judged against the last
     * time the server said what time it was.
     *
     * [serverMillis] is the server's clock at [anchor], the reading taken when `/me/config` answered.
     * Two ways to fail: the phone already disagreed with the server then, or its wall clock has moved
     * since. With no anchor at all there is nothing to judge against, and nothing is claimed.
     */
    fun isSuspiciousAt(serverMillis: Long?, anchor: ClockReading?, now: ClockReading): Boolean {
        if (serverMillis == null || anchor == null) return false
        if (abs(anchor.wallMillis - serverMillis) > SERVER_SKEW_TOLERANCE_MILLIS) return true
        return hasMoved(anchor, now)
    }
}
