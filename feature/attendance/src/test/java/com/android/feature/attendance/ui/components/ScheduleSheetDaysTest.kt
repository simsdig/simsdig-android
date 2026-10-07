package com.android.feature.attendance.ui.components

import com.android.feature.attendance.attendanceSchedule
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.attendanceWeek
import com.android.feature.attendance.slotWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek

/**
 * The schedule sheet as Figma 497:77 draws it (SG-200): one card per schedule of every weekday of the
 * reader's group, Masuk and Pulang with their windows and times, Kehadiran berkala where asked.
 */
class ScheduleSheetDaysTest {

    private val school = attendanceSchedule(
        scheduleId = "sekolah",
        window = slotWindow(
            checkInOpenAt = "06:00", startAt = "07:00", checkInCloseAt = "10:00",
            checkOutOpenAt = "14:00", endAt = "15:00", checkOutCloseAt = "18:00"
        )
    )

    private fun weekdays(vararg days: DayOfWeek, schedules: List<com.android.feature.attendance.domain.model.AttendanceSchedule>) =
        days.associateWith { schedules }

    @Test
    fun `a student's week lists Monday to Friday with both gates, as the design writes them`() {
        val week = attendanceWeek(
            days = weekdays(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
                schedules = listOf(school)
            )
        )

        val days = scheduleDays(week)

        assertEquals(listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat"), days.map { it.day })
        assertEquals(
            listOf(
                ScheduleGateUi("Masuk", "Dibuka 06.00 – 10.00", "07.00"),
                ScheduleGateUi("Pulang", "Dibuka 14.00 – 18.00", "15.00")
            ),
            days.first().gates
        )
        assertNull(days.first().periodic)
    }

    @Test
    fun `a teacher's week runs to Saturday, Monday first whatever order it was read in`() {
        val week = attendanceWeek(
            days = weekdays(
                DayOfWeek.SATURDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
                schedules = listOf(school)
            )
        )

        assertEquals(
            listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"),
            scheduleDays(week).map { it.day }
        )
    }

    @Test
    fun `a day with two schedules shows a card for each, numbered`() {
        val evening = attendanceSchedule(
            scheduleId = "malam",
            window = slotWindow(
                checkInOpenAt = "18:00", startAt = "19:00", checkInCloseAt = "20:00",
                checkOutOpenAt = "22:00", endAt = "23:00", checkOutCloseAt = "23:59"
            )
        )
        val week = attendanceWeek(
            days = mapOf(DayOfWeek.MONDAY to listOf(school, evening), DayOfWeek.TUESDAY to listOf(school))
        )

        val days = scheduleDays(week)

        assertEquals(listOf("Senin · Jadwal 1", "Senin · Jadwal 2", "Selasa"), days.map { it.day })
        assertEquals("19.00", days[1].gates.first().time)
        assertEquals("Dibuka 22.00 – 23.59", days[1].gates.last().window)
    }

    @Test
    fun `Pulang shows only when the schedule asks for a check-out`() {
        val arrivalOnly = attendanceSchedule(
            window = slotWindow(checkOutOpenAt = null, endAt = null, checkOutCloseAt = null),
            requiresCheckOut = false
        )
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(arrivalOnly)))

        assertEquals(listOf("Masuk"), scheduleDays(week).single().gates.map { it.label })
    }

    @Test
    fun `Kehadiran berkala shows only when an interval is set`() {
        val periodic = school.copy(window = school.window.copy(periodicTapIntervalMinutes = 30))
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(periodic), DayOfWeek.TUESDAY to listOf(school)))

        val days = scheduleDays(week)

        assertEquals("Setiap 30 menit", days[0].periodic)
        assertNull(days[1].periodic)
    }

    @Test
    fun `a week with no schedule says so`() {
        val sheet = scheduleSheet(attendanceWeek(groupId = null, days = emptyMap()), DayOfWeek.MONDAY, attendanceSlot())

        assertEquals(emptyList<ScheduleDayUi>(), sheet.days)
        assertEquals("Tidak ada jadwal presensi.", sheet.emptyMessage)
    }

    @Test
    fun `before a week is read the sheet shows today's schedules`() {
        val slot = attendanceSlot(schedules = listOf(school), requiresCheckOut = true)

        val sheet = scheduleSheet(week = null, today = DayOfWeek.WEDNESDAY, slot = slot)

        assertEquals(listOf("Rabu"), sheet.days.map { it.day })
        assertEquals("Tidak ada jadwal presensi hari ini.", scheduleSheet(null, DayOfWeek.WEDNESDAY, null).emptyMessage)
    }

    @Test
    fun `today's window alone, from a server that sends no schedules, keeps the slot's check-out rule`() {
        val slot = attendanceSlot(schedules = emptyList(), requiresCheckOut = false)

        val sheet = scheduleSheet(week = null, today = DayOfWeek.FRIDAY, slot = slot)

        assertEquals(listOf("Masuk"), sheet.days.single().gates.map { it.label })
    }
}
