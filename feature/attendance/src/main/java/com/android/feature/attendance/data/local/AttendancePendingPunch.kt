package com.android.feature.attendance.data.local

import com.android.feature.attendance.domain.usecase.ClockReading
import com.google.gson.annotations.SerializedName

/**
 * [clientRequestId] is the SAME idempotency key the original attempt used, reused on replay.
 * [localPhotoFilePath], never an upload key, is re-presigned and re-uploaded by the worker.
 *
 * Saved as JSON with explicit keys: R8 renames fields, and a renamed key cannot be read back after an update.
 * Tap fields are 0/null on entries from older builds (Gson leaves a primitive at zero); replay then falls back to [queuedAtEpochMillis].
 */
data class AttendancePendingPunch(
    @field:SerializedName("clientRequestId") val clientRequestId: String,
    @field:SerializedName("slotId") val slotId: String,
    @field:SerializedName("isCheckIn") val isCheckIn: Boolean,
    @field:SerializedName("latitude") val latitude: Double?,
    @field:SerializedName("longitude") val longitude: Double?,
    @field:SerializedName("accuracyMeters") val accuracyMeters: Float?,
    @field:SerializedName("note") val note: String?,
    @field:SerializedName("localPhotoFilePath") val localPhotoFilePath: String?,
    @field:SerializedName("queuedAtEpochMillis") val queuedAtEpochMillis: Long,
    @field:SerializedName("tapWallMillis") val tapWallMillis: Long = 0L,
    @field:SerializedName("tapElapsedMillis") val tapElapsedMillis: Long = 0L,
    @field:SerializedName("tapBootCount") val tapBootCount: Int? = null,
    // Sticky: never cleared once set, or setting the clock back before the network returns would wipe it.
    @field:SerializedName("isClockChanged") val isClockChanged: Boolean = false
) {
    val occurredAtEpochMillis: Long
        get() = tapWallMillis.takeIf { it > 0L } ?: queuedAtEpochMillis

    val tapReading: ClockReading?
        get() = if (tapWallMillis > 0L && tapElapsedMillis > 0L) {
            ClockReading(wallMillis = tapWallMillis, elapsedMillis = tapElapsedMillis, bootCount = tapBootCount)
        } else {
            null
        }
}
