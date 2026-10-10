package com.android.feature.attendance.domain.model

import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.domain.usecase.ClockReading
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * A saved answer is usable only on the day it describes: its `serverTime` and the phone's clock name
 * the same date in the answer's own `timeZone` (SG-199). Anything else would offer another day's
 * slot as today's.
 */
class SavedAttendanceConfigTest {

    private val receivedAt = ClockReading(wallMillis = 0L, elapsedMillis = 0L, bootCount = null)

    private fun saved(serverTime: String, timeZone: String = "Asia/Makassar") =
        SavedAttendanceConfig(attendanceConfig(serverTime = serverTime, timeZone = timeZone), receivedAt)

    private fun at(instant: String) = Instant.parse(instant).toEpochMilli()

    @Test
    fun `an answer from this morning is usable this evening`() {
        // 07:00 and 21:30 WITA, both 7 Oktober.
        assertTrue(saved("2026-10-06T23:00:00Z").isForDateOf(at("2026-10-07T13:30:00Z")))
    }

    @Test
    fun `an answer from yesterday is not`() {
        assertFalse(saved("2026-10-06T01:00:00Z").isForDateOf(at("2026-10-07T01:00:00Z")))
    }

    /** 23:30 WITA on the 6th is already the 7th in UTC; the answer's own zone decides. */
    @Test
    fun `the date is read in the answer's own zone, not in UTC`() {
        assertFalse(saved("2026-10-06T15:30:00Z").isForDateOf(at("2026-10-06T16:30:00Z")))
        assertTrue(saved("2026-10-06T16:30:00Z").isForDateOf(at("2026-10-07T15:00:00Z")))
    }

    @Test
    fun `a server time with an offset reads the same`() {
        assertTrue(saved("2026-10-07T07:00:00+08:00").isForDateOf(at("2026-10-07T10:00:00Z")))
    }

    @Test
    fun `an answer whose date cannot be read is not usable`() {
        assertFalse(saved("kemarin").isForDateOf(at("2026-10-07T01:00:00Z")))
        assertFalse(saved("2026-10-07T01:00:00Z", timeZone = "Mars/Olympus").isForDateOf(at("2026-10-07T01:00:00Z")))
    }
}
