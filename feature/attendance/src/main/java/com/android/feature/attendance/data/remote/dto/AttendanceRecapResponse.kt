package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

// NOTE: the backend `meta` envelope field is intentionally omitted, same convention as the rest
// of this package.

data class AttendanceRecapResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: AttendanceRecapDto? = null
)

// The count keys are the outcome enum's own spelling, so they are UPPERCASE on the wire — the
// service spreads its `{ PENDING, PRESENT, PERMIT, ABSENT }` tally straight into the result.
data class AttendanceRecapDto(
    @field:SerializedName("from") val from: String? = null,
    @field:SerializedName("to") val to: String? = null,
    @field:SerializedName("PENDING") val pending: Int? = null,
    @field:SerializedName("PRESENT") val present: Int? = null,
    @field:SerializedName("PERMIT") val permit: Int? = null,
    @field:SerializedName("ABSENT") val absent: Int? = null,
    @field:SerializedName("late") val late: Int? = null,
    @field:SerializedName("total") val total: Int? = null
)
