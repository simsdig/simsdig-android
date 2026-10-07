package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * GET /attendance/me/schedule (SG-198): the caller's weekly schedule and the dates they are on
 * holiday, what Presensi keeps for offline use (KB SG-A-12 rules 99 and 100).
 *
 * Saved on the phone exactly as it arrived (see
 * [com.android.feature.attendance.data.local.AttendanceOfflineCache]), so every field names its own key.
 */
data class AttendanceWeekResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: AttendanceWeekDto? = null
)

data class AttendanceWeekDto(
    /** IANA zone the times and dates are in. */
    @field:SerializedName("timeZone") val timeZone: String? = null,
    /** The caller's group from tomorrow, or null: then every day of [week] is empty. */
    @field:SerializedName("group") val group: AttendanceWeekGroupDto? = null,
    /** Seven entries, Monday (1) to Sunday (7), each as it stands from tomorrow on. */
    @field:SerializedName("week") val week: List<AttendanceWeekDayDto>? = null,
    /** Every date of the asked range the caller is on holiday, one entry per date. */
    @field:SerializedName("holidays") val holidays: List<AttendanceHolidayDto>? = null
)

data class AttendanceWeekGroupDto(
    /** The group id — the same value `/me/config` sends as `slotId`. */
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null
)

data class AttendanceWeekDayDto(
    /** ISO weekday: 1 is Monday (Senin), 7 is Sunday (Minggu). */
    @field:SerializedName("dayOfWeek") val dayOfWeek: Int? = null,
    /** Empty on a day that owes no attendance. Earliest first. */
    @field:SerializedName("schedules") val schedules: List<AttendanceScheduleDto>? = null
)
