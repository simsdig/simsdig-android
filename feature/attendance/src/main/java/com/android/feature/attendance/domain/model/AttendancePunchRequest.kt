package com.android.feature.attendance.domain.model

/**
 * Body for POST /attendance/me/check-in|check-out. [clientRequestId] is the idempotency key — unique
 * per punch attempt, reused across retries/offline replay of that same attempt.
 *
 * A punch carries no status: Izin, Sakit, Dinas Luar and Cuti are submitted on their own
 * ([AttendanceSubmissionRequest]), and the server strips a `reasonCode` an older build still sends.
 */
data class AttendancePunchRequest(
    val slotId: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val photoKey: String? = null,
    val note: String? = null,
    val clientRequestId: String,
    /**
     * A punch the device queued while offline (KB SG-A-12 rule 86). The server then judges it by
     * [occurredAt] instead of its own clock, and refuses it once its day has ended.
     */
    val isOffline: Boolean = false,
    /** The phone's clock at the tap, as an ISO instant. Sent only with [isOffline]. */
    val occurredAt: String? = null,
    /** The app saw the phone clock moved by hand. Stored as "mencurigakan"; decides nothing. */
    val isClockChanged: Boolean = false
)
