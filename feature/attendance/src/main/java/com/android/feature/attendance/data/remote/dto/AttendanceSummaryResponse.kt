package com.android.feature.attendance.data.remote.dto

import com.google.gson.annotations.SerializedName

// NOTE: the legacy `meta` field is intentionally dropped (see AttendanceResponse.kt).

data class AttendanceSummaryResponse(
    @field:SerializedName("success")
    val success: Boolean? = null,
    @field:SerializedName("message")
    val message: String? = null,
    @field:SerializedName("errors")
    val errors: List<Any?>? = null,
    @field:SerializedName("result")
    val result: ResultAttendanceSummary? = null
)

data class ResultAttendanceSummary(
    @field:SerializedName("present")
    val present: Int? = null,
    @field:SerializedName("permit")
    val permit: Int? = null,
    @field:SerializedName("sick")
    val sick: Int? = null,
    @field:SerializedName("onDuty")
    val onDuty: Int? = null,
    @field:SerializedName("alpha")
    val alpha: Int? = null,
    @field:SerializedName("total")
    val total: Int? = null
)
