package com.android.feature.attendance.domain.model

/** Body for POST /attendance/me/check-in|check-out. [clientRequestId] is the idempotency key — unique per punch attempt, reused across retries/offline replay of that same attempt. */
data class AttendancePunchRequest(
    val slotId: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val photoKey: String? = null,
    val reasonCode: String? = null,
    val note: String? = null,
    val clientRequestId: String
)
