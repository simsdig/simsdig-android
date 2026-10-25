package com.android.feature.attendance.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

data class AttendanceWeek(
    val timeZone: String,
    val groupId: String?,
    val groupName: String?,
    val days: List<AttendanceWeekDay>,
    val holidays: List<AttendanceHoliday>
) {

    fun schedulesOn(day: DayOfWeek): List<AttendanceSchedule> =
        days.firstOrNull { it.dayOfWeek == day }?.schedules.orEmpty()

    fun holidayOn(date: LocalDate): AttendanceHoliday? {
        val key = date.toString()
        return holidays.firstOrNull { it.date == key }
    }
}

data class AttendanceWeekDay(
    val dayOfWeek: DayOfWeek,
    val schedules: List<AttendanceSchedule>
)
