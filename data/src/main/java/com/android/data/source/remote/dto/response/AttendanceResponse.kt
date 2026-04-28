package com.android.data.source.remote.dto.response

import com.android.data.source.remote.dto.response.base.Meta
import com.google.gson.annotations.SerializedName

/**
 * Common envelope for attendance responses
 */
data class AttendanceResponse(
    @field:SerializedName("result")
    val result: AttendanceRecordDto? = null,

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("meta")
    val meta: Meta? = null,

    @field:SerializedName("message")
    val message: String? = null,

    @field:SerializedName("errors")
    val errors: List<Any?>? = null
)

/**
 * Specific response for GET /api/attendance/today
 */
data class AttendanceTodayResponse(
    @field:SerializedName("result")
    val result: AttendanceTodayResult? = null,

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("meta")
    val meta: Meta? = null,

    @field:SerializedName("message")
    val message: String? = null,

    @field:SerializedName("errors")
    val errors: List<Any?>? = null
)

data class AttendanceTodayResult(
    @field:SerializedName("record")
    val record: AttendanceRecordDto? = null,

    @field:SerializedName("schedule")
    val schedule: DayScheduleDto? = null,

    @field:SerializedName("settings")
    val settings: AttendanceSettingsDto? = null,

    @field:SerializedName("serverTime")
    val serverTime: String? = null
)

/**
 * Response for GET /api/attendance/history
 */
data class AttendanceListResponse(
    @field:SerializedName("result")
    val result: List<AttendanceRecordDto>? = null,

    @field:SerializedName("success")
    val success: Boolean? = null,

    @field:SerializedName("meta")
    val meta: Meta? = null,

    @field:SerializedName("message")
    val message: String? = null,

    @field:SerializedName("errors")
    val errors: List<Any?>? = null
)

data class AttendanceRecordDto(
    @field:SerializedName("id")
    val id: String? = null,

    @field:SerializedName("userId")
    val userId: String? = null,

    @field:SerializedName("date")
    val date: String? = null,

    @field:SerializedName("status")
    val status: String? = null,

    @field:SerializedName("checkInAt")
    val checkInAt: String? = null,

    @field:SerializedName("checkOutAt")
    val checkOutAt: String? = null,

    @field:SerializedName("checkInMethod")
    val checkInMethod: String? = null,

    @field:SerializedName("checkOutMethod")
    val checkOutMethod: String? = null,

    @field:SerializedName("checkInGps")
    val checkInGps: GpsDto? = null,

    @field:SerializedName("checkOutGps")
    val checkOutGps: GpsDto? = null,

    @field:SerializedName("image")
    val image: String? = null,

    @field:SerializedName("isOutOfZone")
    val isOutOfZone: Boolean? = null,

    @field:SerializedName("memo")
    val memo: String? = null,

    @field:SerializedName("lateDuration")
    val lateDuration: Int? = null,

    @field:SerializedName("earlyDepartureDuration")
    val earlyDepartureDuration: Int? = null,

    @field:SerializedName("notes")
    val notes: String? = null,

    @field:SerializedName("evidenceUrl")
    val evidenceUrl: String? = null,

    @field:SerializedName("letterId")
    val letterId: String? = null,

    @field:SerializedName("markedById")
    val markedById: String? = null,

    @field:SerializedName("createdAt")
    val createdAt: String? = null,

    @field:SerializedName("updatedAt")
    val updatedAt: String? = null,

    @field:SerializedName("user")
    val user: AttendanceUser? = null
)

data class GpsDto(
    @field:SerializedName("latitude")
    val latitude: Double? = null,

    @field:SerializedName("longitude")
    val longitude: Double? = null,

    @field:SerializedName("address")
    val address: String? = null
)

data class AttendanceUser(
    @field:SerializedName("name")
    val name: String? = null,

    @field:SerializedName("image")
    val image: String? = null,

    @field:SerializedName("userType")
    val userType: String? = null
)
