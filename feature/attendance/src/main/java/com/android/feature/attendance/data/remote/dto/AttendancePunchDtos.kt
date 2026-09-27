package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * The shared Gson has `serializeNulls` off, so every null here is left out of the body — which is
 * what the server's schema wants: `isOffline`, `occurredAt` and `isClockChanged` are optional, and
 * an explicit `null` would be refused as "not a boolean".
 */
data class AttendancePunchRequestDto(
    @field:SerializedName("slotId") val slotId: String,
    @field:SerializedName("latitude") val latitude: Double? = null,
    @field:SerializedName("longitude") val longitude: Double? = null,
    @field:SerializedName("accuracyMeters") val accuracyMeters: Float? = null,
    @field:SerializedName("photoKey") val photoKey: String? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("clientRequestId") val clientRequestId: String,
    @field:SerializedName("isOffline") val isOffline: Boolean? = null,
    @field:SerializedName("occurredAt") val occurredAt: String? = null,
    @field:SerializedName("isClockChanged") val isClockChanged: Boolean? = null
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
    @field:SerializedName("groupId") val groupId: String? = null,
    @field:SerializedName("scheduleId") val scheduleId: String? = null,
    @field:SerializedName("outcome") val outcome: String? = null,
    @field:SerializedName("statusSource") val statusSource: String? = null,
    @field:SerializedName("letterNumber") val letterNumber: String? = null,
    @field:SerializedName("evidenceKey") val evidenceKey: String? = null,
    @field:SerializedName("checkInAt") val checkInAt: String? = null,
    @field:SerializedName("checkOutAt") val checkOutAt: String? = null,
    @field:SerializedName("isLate") val isLate: Boolean? = null,
    @field:SerializedName("lateMinutes") val lateMinutes: Int? = null,
    @field:SerializedName("isEarlyLeave") val isEarlyLeave: Boolean? = null,
    @field:SerializedName("earlyLeaveMinutes") val earlyLeaveMinutes: Int? = null,
    @field:SerializedName("missingCheckIn") val missingCheckIn: Boolean? = null,
    @field:SerializedName("missingCheckOut") val missingCheckOut: Boolean? = null,
    @field:SerializedName("workMinutes") val workMinutes: Int? = null,
    @field:SerializedName("note") val note: String? = null,
    /**
     * A check-in that found the day already established (CR-612).
     *
     * The punch succeeded and deliberately wrote nothing: the arrival was already on record, whether
     * the phone or the fingerprint machine put it there. Only `/me/check-in` and `/me/check-out` send
     * this field — `/me/history` rows have nothing to say about it.
     */
    @field:SerializedName("alreadyPresent") val alreadyPresent: Boolean? = null
)

data class AttendanceSubmissionRequestDto(
    @field:SerializedName("status") val status: String,
    @field:SerializedName("from") val from: String,
    @field:SerializedName("to") val to: String,
    @field:SerializedName("photoKey") val photoKey: String? = null,
    @field:SerializedName("note") val note: String? = null
)

data class PeriodicTapRequestDto(
    @field:SerializedName("slotId") val slotId: String,
    @field:SerializedName("latitude") val latitude: Double? = null,
    @field:SerializedName("longitude") val longitude: Double? = null,
    @field:SerializedName("accuracyMeters") val accuracyMeters: Float? = null,
    @field:SerializedName("photoKey") val photoKey: String? = null,
    @field:SerializedName("note") val note: String? = null,
    @field:SerializedName("clientRequestId") val clientRequestId: String
)

data class PeriodicTapResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: PeriodicTapResultDto? = null
)

data class PeriodicTapResultDto(
    @field:SerializedName("occurredAt") val occurredAt: String? = null,
    @field:SerializedName("alreadyRecorded") val alreadyRecorded: Boolean? = null,
    @field:SerializedName("coverage") val coverage: PeriodicTapCoverageDto? = null
)

data class PeriodicTapCoverageDto(
    @field:SerializedName("required") val required: Int? = null,
    @field:SerializedName("met") val met: Int? = null
)
