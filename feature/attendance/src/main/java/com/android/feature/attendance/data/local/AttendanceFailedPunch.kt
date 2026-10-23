package com.android.feature.attendance.data.local

import com.google.gson.annotations.SerializedName

data class AttendanceFailedPunch(
    @field:SerializedName("clientRequestId") val clientRequestId: String,
    @field:SerializedName("slotId") val slotId: String,
    @field:SerializedName("isCheckIn") val isCheckIn: Boolean,
    @field:SerializedName("note") val note: String?,
    @field:SerializedName("photoFilePath") val photoFilePath: String?,
    @field:SerializedName("message") val message: String?,
    @field:SerializedName("queuedAtEpochMillis") val queuedAtEpochMillis: Long,
    @field:SerializedName("failedAtEpochMillis") val failedAtEpochMillis: Long
)
