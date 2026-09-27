package com.android.feature.attendance.domain.usecase

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The suspicious marker (KB SG-A-12 rule 86): did the phone clock move by hand around a punch queued
 * offline? Every case is a pair of readings, because a changed clock leaves no trace in the wall
 * clock alone — only in the gap between it and the monotonic one.
 */
class ClockIntegrityTest {

    private val minute = 60_000L
    private val tap = ClockReading(wallMillis = 1_000_000_000L, elapsedMillis = 5_000_000L, bootCount = 3)

    private fun later(wallDelta: Long, elapsedDelta: Long, bootCount: Int? = 3) = ClockReading(
        wallMillis = tap.wallMillis + wallDelta,
        elapsedMillis = tap.elapsedMillis + elapsedDelta,
        bootCount = bootCount
    )

    @Test
    fun `both clocks moving together is an honest phone`() {
        assertFalse(ClockIntegrity.hasMoved(tap, later(wallDelta = 90 * minute, elapsedDelta = 90 * minute)))
    }

    @Test
    fun `a network correction of a few seconds is not a changed clock`() {
        assertFalse(ClockIntegrity.hasMoved(tap, later(wallDelta = 10 * minute + 20_000L, elapsedDelta = 10 * minute)))
    }

    @Test
    fun `setting the clock forward while a tap waits is caught`() {
        // The reader tapped at 06:50 with the clock set back, then put it right before going online.
        assertTrue(ClockIntegrity.hasMoved(tap, later(wallDelta = 75 * minute, elapsedDelta = 5 * minute)))
    }

    @Test
    fun `setting the clock back is caught just the same`() {
        assertTrue(ClockIntegrity.hasMoved(tap, later(wallDelta = -60 * minute, elapsedDelta = 2 * minute)))
    }

    @Test
    fun `after a reboot a boot that seems to predate the tap means the clock went back`() {
        // The monotonic clock restarted, so the gap can't be measured — but the phone booted at
        // now.wall - now.elapsed, and it cannot have booted before a tap it made earlier.
        val rebootedBehind = ClockReading(
            wallMillis = tap.wallMillis - 30 * minute,
            elapsedMillis = 10 * minute,
            bootCount = 4
        )

        assertTrue(ClockIntegrity.hasMoved(tap, rebootedBehind))
    }

    @Test
    fun `after a reboot a boot that followed the tap is honest`() {
        val rebootedLater = ClockReading(
            wallMillis = tap.wallMillis + 60 * minute,
            elapsedMillis = 20 * minute,
            bootCount = 4
        )

        assertFalse(ClockIntegrity.hasMoved(tap, rebootedLater))
    }

    @Test
    fun `without a boot count a monotonic clock that ran backwards is taken as a reboot`() {
        val noBootCount = tap.copy(bootCount = null)
        val rebooted = ClockReading(wallMillis = tap.wallMillis + 60 * minute, elapsedMillis = 1_000L, bootCount = null)

        assertFalse(ClockIntegrity.hasMoved(noBootCount, rebooted))
        assertTrue(
            ClockIntegrity.hasMoved(
                noBootCount,
                ClockReading(wallMillis = tap.wallMillis - 60 * minute, elapsedMillis = 1_000L, bootCount = null)
            )
        )
    }

    // ---- against the server, at the tap ----

    @Test
    fun `a phone that agreed with the server and has not moved since is trusted`() {
        val anchor = tap
        assertFalse(
            ClockIntegrity.isSuspiciousAt(
                serverMillis = anchor.wallMillis + 30_000L,
                anchor = anchor,
                now = later(wallDelta = 20 * minute, elapsedDelta = 20 * minute)
            )
        )
    }

    @Test
    fun `a phone that already disagreed with the server by more than five minutes is not`() {
        // Set back before the app was even opened: nothing moves afterwards, but the offset is there.
        assertTrue(
            ClockIntegrity.isSuspiciousAt(
                serverMillis = tap.wallMillis + 45 * minute,
                anchor = tap,
                now = later(wallDelta = minute, elapsedDelta = minute)
            )
        )
    }

    @Test
    fun `a phone whose clock moved after the config arrived is not`() {
        assertTrue(
            ClockIntegrity.isSuspiciousAt(
                serverMillis = tap.wallMillis,
                anchor = tap,
                now = later(wallDelta = -40 * minute, elapsedDelta = 3 * minute)
            )
        )
    }

    @Test
    fun `with no anchor nothing is claimed`() {
        assertFalse(ClockIntegrity.isSuspiciousAt(serverMillis = null, anchor = tap, now = tap))
        assertFalse(ClockIntegrity.isSuspiciousAt(serverMillis = tap.wallMillis, anchor = null, now = tap))
    }
}
