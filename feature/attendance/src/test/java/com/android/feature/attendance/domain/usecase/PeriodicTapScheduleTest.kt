package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.SlotWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The periods a schedule asks a periodic tap in (KB SG-A-12 rules 17 and 90), cut the way Core's
 * `computePeriodicCoverage` counts them — asking in a period the server would not count would be
 * asking for nothing.
 */
class PeriodicTapScheduleTest {

    private fun minutes(time: String) = PeriodicTapSchedule.parseMinutes(time)!!

    @Test
    fun `a schedule with no interval or no end time asks for nothing`() {
        assertNull(PeriodicTapSchedule.from(SlotWindow(startAt = "07:00", endAt = "15:00")))
        assertNull(PeriodicTapSchedule.from(SlotWindow(startAt = "07:00", endAt = null, periodicTapIntervalMinutes = 30)))
        assertNull(PeriodicTapSchedule.from(SlotWindow(startAt = "07:00", endAt = "15:00", periodicTapIntervalMinutes = 0)))
        assertNull(PeriodicTapSchedule.from(null))
    }

    @Test
    fun `an end before the start asks for nothing rather than a negative day`() {
        assertNull(PeriodicTapSchedule.from(SlotWindow(startAt = "15:00", endAt = "07:00", periodicTapIntervalMinutes = 30)))
    }

    @Test
    fun `the last period runs on to the end rather than leaving a stub`() {
        // Core's own example: 07:00 to 15:00 every 45 minutes is ten periods, the tenth 75 minutes long.
        val schedule = PeriodicTapSchedule.from(
            SlotWindow(startAt = "07:00", endAt = "15:00", periodicTapIntervalMinutes = 45)
        )!!

        assertEquals(10, schedule.periodCount)
        val last = schedule.periodAt(minutes("14:50"))!!
        assertEquals(9, last.index)
        assertEquals(minutes("13:45"), last.startMinute)
        assertEquals(minutes("15:00"), last.endMinute)
    }

    @Test
    fun `a span shorter than one interval is still one period`() {
        val schedule = PeriodicTapSchedule(startMinute = minutes("07:00"), endMinute = minutes("07:20"), intervalMinutes = 30)

        assertEquals(1, schedule.periodCount)
        assertEquals(0, schedule.periodAt(minutes("07:10"))!!.index)
    }

    @Test
    fun `no period is asked for outside the school hours`() {
        val schedule = PeriodicTapSchedule(startMinute = minutes("07:00"), endMinute = minutes("15:00"), intervalMinutes = 30)

        assertNull(schedule.periodAt(minutes("06:59")))
        assertNull(schedule.periodAt(minutes("15:01")))
        // The end minute itself still belongs to the last period.
        assertEquals(15, schedule.periodAt(minutes("15:00"))!!.index)
    }

    @Test
    fun `a period holds its start and not its end, except the last`() {
        val schedule = PeriodicTapSchedule(startMinute = minutes("07:00"), endMinute = minutes("08:00"), intervalMinutes = 30)
        val first = schedule.periodAt(minutes("07:00"))!!
        val last = schedule.periodAt(minutes("07:45"))!!

        assertTrue(first.contains(minutes("07:00")))
        assertFalse(first.contains(minutes("07:30")))
        assertTrue(last.contains(minutes("08:00")))
    }

    @Test
    fun `the next period is the first before the day starts and none after the last`() {
        val schedule = PeriodicTapSchedule(startMinute = minutes("07:00"), endMinute = minutes("08:00"), intervalMinutes = 30)

        assertEquals(minutes("07:00"), schedule.nextPeriodAfter(minutes("06:00"))!!.startMinute)
        assertEquals(minutes("07:30"), schedule.nextPeriodAfter(minutes("07:10"))!!.startMinute)
        assertNull(schedule.nextPeriodAfter(minutes("07:40")))
        assertNull(schedule.nextPeriodAfter(minutes("09:00")))
    }

    @Test
    fun `a time that is not HH mm reads as nothing`() {
        assertNull(PeriodicTapSchedule.parseMinutes("7"))
        assertNull(PeriodicTapSchedule.parseMinutes("25:00"))
        assertNull(PeriodicTapSchedule.parseMinutes("aa:bb"))
        assertEquals(7 * 60 + 5, PeriodicTapSchedule.parseMinutes("07:05"))
    }

    @Test
    fun `minutes of the day read back the way the screen writes a time`() {
        assertEquals("07.05", PeriodicTapSchedule.formatMinutes(7 * 60 + 5))
        assertEquals("15.00", PeriodicTapSchedule.formatMinutes(15 * 60))
    }
}
