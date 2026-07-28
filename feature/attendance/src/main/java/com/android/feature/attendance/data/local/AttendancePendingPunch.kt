package com.android.feature.attendance.data.local

/**
 * A day-attendance check-in/out made while offline, queued for replay. [clientRequestId] is the
 * SAME idempotency key the original attempt generated, reused verbatim on replay. [localPhotoFilePath]
 * — never an upload key — is re-presigned and re-uploaded fresh by the worker at replay time.
 */
data class AttendancePendingPunch(
    val clientRequestId: String,
    val slotId: String,
    val isCheckIn: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val reasonCode: String?,
    val note: String?,
    val localPhotoFilePath: String?,
    val queuedAtEpochMillis: Long
)
