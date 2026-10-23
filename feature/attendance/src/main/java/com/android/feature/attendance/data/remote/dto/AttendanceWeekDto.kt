package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

data class AttendanceWeekResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: AttendanceWeekDto? = null
)

data class AttendanceWeekDto(
    @field:SerializedName("timeZone") val timeZone: String? = null,
    @field:SerializedName("group") val group: AttendanceWeekGroupDto? = null,
    @field:SerializedName("week") val week: List<AttendanceWeekDayDto>? = null,
    @field:SerializedName("holidays") val holidays: List<AttendanceHolidayDto>? = null
)

data class AttendanceWeekGroupDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null
)

data class AttendanceWeekDayDto(
    @field:SerializedName("dayOfWeek") val dayOfWeek: Int? = null,
    @field:SerializedName("schedules") val schedules: List<AttendanceScheduleDto>? = null
)
