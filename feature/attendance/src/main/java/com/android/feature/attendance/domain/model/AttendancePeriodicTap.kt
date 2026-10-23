package com.android.feature.attendance.domain.model

data class PeriodicTapRequest(
    val slotId: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val photoKey: String? = null,
    val note: String? = null,
    val clientRequestId: String
)

data class PeriodicTapResult(
    val occurredAt: String,
    val alreadyRecorded: Boolean,
    val requiredPeriods: Int,
    val metPeriods: Int
)
