package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.SCHOOL_TIME_ZONE
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceHoliday
import com.android.feature.attendance.attendanceSchedule
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.attendanceWeek
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.slotWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * A later day drawn offline from the saved week (SG-200, KB SG-A-12 rules 99, 100 and 103): its
 * windows, its holiday, or no schedule at all — and the button the server would have offered.
 */
class OfflineDayTest {

    private val zone = ZoneId.of(SCHOOL_TIME_ZONE)

    /** Monday 5 October 2026 at [hour]:[minute] in the school's zone. */
    private fun monday(hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 10, 5, hour, minute, 0, 0, zone)

    /** What the phone kept from an earlier day: its zones, its statuses and a slot for the group. */
    private val saved = attendanceConfig(
        serverTime = "2026-10-02T01:00:00Z",
        slots = listOf(attendanceSlot(slotId = "slot-1", label = "Siswa", state = SlotState.DONE, checkInAt = "2026-10-02T00:05:00Z"))
    )

    private val morning = attendanceSchedule(
        scheduleId = "pagi",
        window = slotWindow(
            checkInOpenAt = "06:00", startAt = "07:00", checkInCloseAt = "10:00",
            checkOutOpenAt = "14:00", endAt = "15:00", checkOutCloseAt = "18:00"
        )
    )
    private val evening = attendanceSchedule(
        scheduleId = "malam",
        window = slotWindow(
            checkInOpenAt = "18:30", startAt = "19:00", checkInCloseAt = "20:00",
            checkOutOpenAt = "22:00", endAt = "23:00", checkOutCloseAt = "23:59"
        ),
        photoPolicy = PhotoPolicy.REQUIRED
    )

    @Test
    fun `a weekday is drawn with the windows the week saved for it`() {
        val day = OfflineDay.config(saved, attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(morning))), monday(8))

        val slot = day.slots.single()
        assertEquals(morning.window, slot.window)
        assertEquals(listOf(morning), slot.schedules)
        assertEquals("pagi", slot.scheduleId)
        assertEquals(SlotState.CHECK_IN, slot.state)
        assertNull(slot.checkInAt)
        assertNull(day.holiday)
    }

    @Test
    fun `what does not change with the day is the saved config's`() {
        val day = OfflineDay.config(saved, attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(morning))), monday(8))

        assertEquals(saved.zones, day.zones)
        assertEquals(saved.submittableStatuses, day.submittableStatuses)
        assertEquals(saved.timeZone, day.timeZone)
        assertEquals(saved.serverTime, day.serverTime)
        assertEquals("slot-1", day.slots.single().slotId)
        assertEquals("Siswa", day.slots.single().label)
    }

    @Test
    fun `a holiday date is a day off named after the holiday, whatever the weekday holds`() {
        val week = attendanceWeek(
            days = mapOf(DayOfWeek.MONDAY to listOf(morning)),
            holidays = listOf(attendanceHoliday(date = "2026-10-05", kind = HolidayKind.SCHOOL_HOLIDAY, title = "Hari Guru"))
        )

        val day = OfflineDay.config(saved, week, monday(8))

        assertTrue(day.slots.isEmpty())
        assertEquals("Hari Guru", day.holiday?.title)
    }

    @Test
    fun `a holiday on another date leaves the day as the week has it`() {
        val week = attendanceWeek(
            days = mapOf(DayOfWeek.MONDAY to listOf(morning)),
            holidays = listOf(attendanceHoliday(date = "2026-10-06", title = "Besok libur"))
        )

        val day = OfflineDay.config(saved, week, monday(8))

        assertNull(day.holiday)
        assertEquals(1, day.slots.size)
    }

    @Test
    fun `a weekday with no schedule owes nothing and names no holiday`() {
        val day = OfflineDay.config(saved, attendanceWeek(days = mapOf(DayOfWeek.TUESDAY to listOf(morning))), monday(8))

        assertTrue(day.slots.isEmpty())
        assertNull(day.holiday)
    }

    @Test
    fun `no group means nothing is owed`() {
        val day = OfflineDay.config(saved, attendanceWeek(groupId = null, days = emptyMap()), monday(8))

        assertTrue(day.slots.isEmpty())
    }

    @Test
    fun `with two schedules the one in force is the one whose range holds now, else the next to open`() {
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(morning, evening)))

        assertEquals("pagi", OfflineDay.config(saved, week, monday(9)).slots.single().scheduleId)
        assertEquals("malam", OfflineDay.config(saved, week, monday(18, 15)).slots.single().scheduleId)
        val evenShift = OfflineDay.config(saved, week, monday(19)).slots.single()
        assertEquals("malam", evenShift.scheduleId)
        assertEquals(PhotoPolicy.REQUIRED, evenShift.photoPolicy)
        assertEquals(listOf(morning, evening), evenShift.schedules)
    }

    @Test
    fun `the button follows the windows as the server would offer it`() {
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(morning)))

        assertEquals(SlotState.NOT_OPEN, OfflineDay.config(saved, week, monday(5, 59)).slots.single().state)
        assertEquals(SlotState.CHECK_IN, OfflineDay.config(saved, week, monday(6)).slots.single().state)
        assertEquals(SlotState.CHECK_IN, OfflineDay.config(saved, week, monday(10)).slots.single().state)
        assertEquals(SlotState.CLOSED, OfflineDay.config(saved, week, monday(10, 1)).slots.single().state)
    }

    @Test
    fun `a check-in still in the queue moves the day on to the check-out`() {
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(morning)))

        val between = OfflineDay.config(saved, week, monday(12), queuedCheckInMinute = 7 * 60).slots.single()
        val leaving = OfflineDay.config(saved, week, monday(15), queuedCheckInMinute = 7 * 60).slots.single()
        val done = OfflineDay.config(saved, week, monday(15), queuedCheckInMinute = 7 * 60, hasQueuedCheckOut = true)

        assertEquals(SlotState.NOT_OPEN, between.state)
        assertEquals(SlotState.CHECK_OUT, leaving.state)
        assertEquals(SlotState.DONE, done.slots.single().state)
    }

    @Test
    fun `a schedule needing no check-out is done with the check-in`() {
        val arrivalOnly = morning.copy(requiresCheckOut = false)
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(arrivalOnly)))

        val slot = OfflineDay.config(saved, week, monday(8), queuedCheckInMinute = 7 * 60).slots.single()

        assertFalse(slot.requiresCheckOut)
        assertEquals(SlotState.DONE, slot.state)
    }

    @Test
    fun `a missed check-in opens the check-out only where the school allows a lone one`() {
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(morning)))

        val strict = OfflineDay.config(saved, week, monday(15))
        val lenient = OfflineDay.config(saved.copy(allowCheckOutWithoutCheckIn = true), week, monday(15))

        assertEquals(SlotState.CLOSED, strict.slots.single().state)
        assertEquals(SlotState.CHECK_OUT, lenient.slots.single().state)
    }

    @Test
    fun `the day's schedule is the one the queued check-in fell in`() {
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(morning, evening)))

        val slot = OfflineDay.config(saved, week, monday(18, 45), queuedCheckInMinute = 7 * 60).slots.single()

        // The minute alone would pick the evening shift; the morning's check-out has closed by now.
        assertEquals("pagi", slot.scheduleId)
        assertEquals(SlotState.CLOSED, slot.state)
    }
}
