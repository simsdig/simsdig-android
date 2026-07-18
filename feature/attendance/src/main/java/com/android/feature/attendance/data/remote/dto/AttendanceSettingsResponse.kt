package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

// NOTE: the legacy `meta` field is intentionally dropped (see AttendanceResponse.kt).

data class AttendanceSettingsResponse(
    val success: Boolean? = null,
    val message: String? = null,
    val errors: List<String>? = null,
    val result: AttendanceSettingsDto? = null
)

data class AttendanceSettingsDto(
    @SerializedName("timezone")
    val timezone: String?,
    @SerializedName("geofence")
    val geofence: GeofenceDto?,
    @SerializedName("lateToleranceMinutes")
    val lateToleranceMinutes: Int?,
    @SerializedName("absentToleranceMinutes")
    val absentToleranceMinutes: Int?,
    @SerializedName("checkOutEnd")
    val checkOutEnd: String?,
    @SerializedName("schedule")
    val schedule: List<DayScheduleDto>?,
    @SerializedName("student")
    val student: RoleSettingDto?,
    @SerializedName("teacher")
    val teacher: RoleSettingDto?,
    @SerializedName("staff")
    val staff: RoleSettingDto?
)

data class RoleSettingDto(
    @SerializedName("timezone")
    val timezone: String?,
    @SerializedName("geofence")
    val geofence: GeofenceDto?,
    @SerializedName("lateToleranceMinutes")
    val lateToleranceMinutes: Int?,
    @SerializedName("absentToleranceMinutes")
    val absentToleranceMinutes: Int?,
    @SerializedName("checkOutEnd")
    val checkOutEnd: String?,
    @SerializedName("schedule")
    val schedule: List<DayScheduleDto>?
)

data class GeofenceDto(
    @SerializedName("type")
    val type: String?,
    @SerializedName("lat")
    val lat: Double?,
    @SerializedName("lng")
    val lng: Double?,
    @SerializedName("radius")
    val radius: Double?,
    @SerializedName("points")
    val points: List<GeofencePointDto>?
)

data class GeofencePointDto(
    @SerializedName("lat")
    val lat: Double?,
    @SerializedName("lng")
    val lng: Double?
)

data class DayScheduleDto(
    @SerializedName("day")
    val day: Int?,
    @SerializedName("isActive")
    val isActive: Boolean?,
    @SerializedName("schoolStart")
    val schoolStart: String?,
    @SerializedName("schoolEnd")
    val schoolEnd: String?,
    @SerializedName("checkInStart")
    val checkInStart: String?,
    @SerializedName("checkInEnd")
    val checkInEnd: String?,
    @SerializedName("checkOutStart")
    val checkOutStart: String?,
    @SerializedName("checkOutEnd")
    val checkOutEnd: String?,
    @SerializedName("checkOutTime")
    val checkOutTime: String?
)
