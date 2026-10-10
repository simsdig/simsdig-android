package com.android.feature.attendance.data.local

import com.android.feature.attendance.InMemoryPreferences
import com.android.feature.attendance.domain.usecase.ClockIntegrity
import com.android.feature.attendance.domain.usecase.ClockReading
import com.android.feature.attendance.pendingPunch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The half of the suspicious marker (KB SG-A-12 rule 86) that lives in the queue: a queued punch
 * remembers the moment it was tapped, and a clock change flags it for good — across every account,
 * because the clock has nothing to do with who is signed in.
 */
class AttendanceOfflineQueueClockTest {

    private val preferences = InMemoryPreferences()
    private var userId: String? = "guru-1"
    private val queue = AttendanceOfflineQueueStore(preferences) { userId }

    private val tap = ClockReading(wallMillis = 1_000_000_000L, elapsedMillis = 5_000_000L, bootCount = 3)

    /** The phone clock set an hour forward, five minutes after the tap. */
    private val movedNow = ClockReading(
        wallMillis = tap.wallMillis + 65 * 60_000L,
        elapsedMillis = tap.elapsedMillis + 5 * 60_000L,
        bootCount = 3
    )

    @Test
    fun `a clock change flags every account's waiting punch`() = runTest {
        queue.add(pendingPunch("punch-guru", tap = tap))
        userId = "siswa-1"
        queue.add(pendingPunch("punch-siswa", tap = tap))

        queue.markClockChanged { entry -> entry.tapReading?.let { ClockIntegrity.hasMoved(it, movedNow) } ?: false }

        assertTrue(queue.getAll().single().isClockChanged)
        userId = "guru-1"
        assertTrue(queue.getAll().single().isClockChanged)
    }

    @Test
    fun `the flag sticks once set, so putting the clock back does not wipe it`() = runTest {
        queue.add(pendingPunch("punch-guru", tap = tap, isClockChanged = true))

        queue.markClockChanged { false }

        assertTrue(queue.getAll().single().isClockChanged)
    }

    @Test
    fun `an honest clock leaves the queue untouched`() = runTest {
        queue.add(pendingPunch("punch-guru", tap = tap))

        queue.markClockChanged { false }

        assertFalse(queue.getAll().single().isClockChanged)
    }

    @Test
    fun `an entry an older build queued is reported at its queue time and has no reading to judge`() {
        val legacy = pendingPunch("legacy", queuedAtEpochMillis = 1_234L)

        assertEquals(1_234L, legacy.occurredAtEpochMillis)
        assertNull(legacy.tapReading)
    }

    @Test
    fun `a tapped entry is reported at the tap, not at the moment it was queued`() {
        val entry = pendingPunch("tapped", queuedAtEpochMillis = tap.wallMillis + 30_000L, tap = tap)

        assertEquals(tap.wallMillis, entry.occurredAtEpochMillis)
        assertEquals(tap, entry.tapReading)
    }
}
