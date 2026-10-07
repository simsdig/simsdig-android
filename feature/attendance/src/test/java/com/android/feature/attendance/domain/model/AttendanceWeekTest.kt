package com.android.feature.attendance.domain.model

import com.android.feature.attendance.attendanceHoliday
import com.android.feature.attendance.attendanceSchedule
import com.android.feature.attendance.attendanceWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** How a date finds its weekday's schedules and its holiday in the saved week (SG-200). */
class AttendanceWeekTest {

    private val week = attendanceWeek(
        days = mapOf(
            DayOfWeek.MONDAY to listOf(attendanceSchedule("pagi"), attendanceSchedule("malam")),
            DayOfWeek.TUESDAY to listOf(attendanceSchedule("pagi"))
        ),
        holidays = listOf(
            attendanceHoliday(date = "2026-08-17", kind = HolidayKind.SCHOOL_HOLIDAY, title = "Hari Kemerdekaan RI"),
            attendanceHoliday(date = "2026-12-25", kind = HolidayKind.SCHOOL_HOLIDAY, title = "Hari Raya Natal")
        )
    )

    @Test
    fun `a holiday is found by its date`() {
        assertEquals("Hari Kemerdekaan RI", week.holidayOn(LocalDate.of(2026, 8, 17))?.title)
        assertEquals("Hari Raya Natal", week.holidayOn(LocalDate.of(2026, 12, 25))?.title)
    }

    @Test
    fun `a date that is not a holiday has none, even on the same day of another month or year`() {
        assertNull(week.holidayOn(LocalDate.of(2026, 8, 18)))
        assertNull(week.holidayOn(LocalDate.of(2027, 8, 17)))
        assertNull(week.holidayOn(LocalDate.of(2026, 9, 17)))
    }

    @Test
    fun `a weekday answers its schedules, and one with none answers nothing`() {
        assertEquals(listOf("pagi", "malam"), week.schedulesOn(DayOfWeek.MONDAY).map { it.scheduleId })
        assertEquals(listOf("pagi"), week.schedulesOn(DayOfWeek.TUESDAY).map { it.scheduleId })
        assertTrue(week.schedulesOn(DayOfWeek.SUNDAY).isEmpty())
    }
}
