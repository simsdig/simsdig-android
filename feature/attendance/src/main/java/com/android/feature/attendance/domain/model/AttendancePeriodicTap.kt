package com.android.feature.attendance.domain.model

/**
 * Body for POST /attendance/me/periodic-tap (KB SG-A-12 rules 17, 18 and 90). The punch fields
 * without the offline ones: a periodic tap is always judged by the server's clock, so it is never
 * queued.
 */
data class PeriodicTapRequest(
    val slotId: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val photoKey: String? = null,
    val note: String? = null,
    val clientRequestId: String
)

/** The tap as recorded, and how much of today's periodic obligation is now met. */
data class PeriodicTapResult(
    /** ISO instant the server recorded the tap at. */
    val occurredAt: String,
    /** The same [PeriodicTapRequest.clientRequestId] was replayed and nothing new was written. */
    val alreadyRecorded: Boolean,
    val requiredPeriods: Int,
    val metPeriods: Int
)
