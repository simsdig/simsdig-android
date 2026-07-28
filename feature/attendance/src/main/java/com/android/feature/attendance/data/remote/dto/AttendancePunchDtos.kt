package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

data class AttendancePunchRequestDto(
    @field:SerializedName("slotId") val slotId: String,
    @field:SerializedName("latitude") val latitude: Double? = null,
    @field:SerializedName("longitude") val longitude: Double? = null,
    @field:SerializedName("accuracyMeters") val accuracyMeters: Float? = null,
    @field:SerializedName("photoKey") val photoKey: String? = null,
    @field:SerializedName("reasonCode") val reasonCode: String? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("clientRequestId") val clientRequestId: String
)

data class AttendanceRecordResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: AttendanceRecordDto? = null
)

data class AttendanceRecordListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<AttendanceRecordDto>? = null
)

data class AttendanceRecordDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("date") val date: String? = null,
    @field:SerializedName("slotId") val slotId: String? = null,
    @field:SerializedName("outcome") val outcome: String? = null,
    @field:SerializedName("reasonId") val reasonId: String? = null,
    @field:SerializedName("checkInAt") val checkInAt: String? = null,
    @field:SerializedName("checkOutAt") val checkOutAt: String? = null,
    @field:SerializedName("isLate") val isLate: Boolean? = null,
    @field:SerializedName("lateMinutes") val lateMinutes: Int? = null,
    @field:SerializedName("isEarlyLeave") val isEarlyLeave: Boolean? = null,
    @field:SerializedName("earlyLeaveMinutes") val earlyLeaveMinutes: Int? = null,
    @field:SerializedName("missingCheckIn") val missingCheckIn: Boolean? = null,
    @field:SerializedName("missingCheckOut") val missingCheckOut: Boolean? = null,
    @field:SerializedName("workMinutes") val workMinutes: Int? = null,
    @field:SerializedName("note") val note: String? = null
)
