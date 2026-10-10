package com.android.feature.attendance.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The caller's weekly schedule and the dates they are on holiday, from GET /attendance/me/schedule
 * (SG-198). Kept on the phone per account so Presensi still knows a day's windows, or that the day is
 * a holiday, while offline (KB SG-A-12 rules 99 and 100).
 *
 * [days] is the group as it stands from tomorrow on: today's own schedules come from `/me/config`
 * whenever it can be read, and this week stands in for any later date by its weekday.
 */
data class AttendanceWeek(
    /** IANA zone the times and dates are in. */
    val timeZone: String,
    /** The group [days] belongs to — the same id `/me/config` sends as `slotId`. Null with no group. */
    val groupId: String?,
    val groupName: String?,
    /** Monday first. A weekday with no schedule owes no attendance (KB SG-A-12 rule 12). */
    val days: List<AttendanceWeekDay>,
    /** Every date of the range read the caller is on holiday, earliest first. */
    val holidays: List<AttendanceHoliday>
) {

    /** The schedules of [day], earliest first, or none when that weekday owes no attendance. */
    fun schedulesOn(day: DayOfWeek): List<AttendanceSchedule> =
        days.firstOrNull { it.dayOfWeek == day }?.schedules.orEmpty()

    /** The holiday on [date], or null on a date that is not one — or one outside the range read. */
    fun holidayOn(date: LocalDate): AttendanceHoliday? {
        val key = date.toString()
        return holidays.firstOrNull { it.date == key }
    }
}

/** One weekday of [AttendanceWeek]. */
data class AttendanceWeekDay(
    val dayOfWeek: DayOfWeek,
    val schedules: List<AttendanceSchedule>
)
