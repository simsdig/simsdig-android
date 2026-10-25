package com.android.feature.attendance.domain.model

data class AttendancePunchRequest(
    val slotId: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val photoKey: String? = null,
    val note: String? = null,
    val clientRequestId: String,
    val isOffline: Boolean = false,
    val occurredAt: String? = null,
    val isClockChanged: Boolean = false
)
