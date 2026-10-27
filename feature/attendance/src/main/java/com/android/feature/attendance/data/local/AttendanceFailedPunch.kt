package com.android.feature.attendance.data.local

import com.google.gson.annotations.SerializedName

/** [occurredAtEpochMillis] is 0 on entries saved before it existed; [tappedAtEpochMillis] then falls back to the queue time. */
data class AttendanceFailedPunch(
    @field:SerializedName("clientRequestId") val clientRequestId: String,
    @field:SerializedName("slotId") val slotId: String,
    @field:SerializedName("isCheckIn") val isCheckIn: Boolean,
    @field:SerializedName("note") val note: String?,
    @field:SerializedName("photoFilePath") val photoFilePath: String?,
    @field:SerializedName("message") val message: String?,
    @field:SerializedName("queuedAtEpochMillis") val queuedAtEpochMillis: Long,
    @field:SerializedName("failedAtEpochMillis") val failedAtEpochMillis: Long,
    @field:SerializedName("occurredAtEpochMillis") val occurredAtEpochMillis: Long = 0L
) {
    val tappedAtEpochMillis: Long
        get() = occurredAtEpochMillis.takeIf { it > 0L } ?: queuedAtEpochMillis
}
