package com.android.feature.attendance.data.local

import com.android.feature.attendance.domain.usecase.ClockReading

/**
 * A day-attendance check-in/out made while offline, queued for replay. [clientRequestId] is the
 * SAME idempotency key the original attempt generated, reused verbatim on replay. [localPhotoFilePath]
 * — never an upload key — is re-presigned and re-uploaded fresh by the worker at replay time.
 *
 * The replay is sent as an offline punch (KB SG-A-12 rule 86): the server judges it by the phone's
 * time at the tap rather than its own, and marks it suspicious when the app reports a changed clock.
 * The tap fields are read as unknown (0 / null) on an entry an older build queued — Gson leaves a
 * missing primitive at its zero value — and the replay then falls back to [queuedAtEpochMillis].
 */
data class AttendancePendingPunch(
    val clientRequestId: String,
    val slotId: String,
    val isCheckIn: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val note: String?,
    val localPhotoFilePath: String?,
    val queuedAtEpochMillis: Long,
    /** The phone's wall clock when the reader tapped — the punch's own time. */
    val tapWallMillis: Long = 0L,
    /** The monotonic clock at the tap, to tell later whether the wall clock was moved. */
    val tapElapsedMillis: Long = 0L,
    val tapBootCount: Int? = null,
    /**
     * Sticky: set as soon as the app sees the clock moved — at the tap itself, when the system
     * announces a time change, or at replay — and never cleared, so setting the clock back before
     * the network returns does not wipe it.
     */
    val isClockChanged: Boolean = false
) {
    /** The time the punch is reported at: the tap, or the queue time for an entry that predates it. */
    val occurredAtEpochMillis: Long
        get() = tapWallMillis.takeIf { it > 0L } ?: queuedAtEpochMillis

    /** The reading taken at the tap, or null for an entry an older build queued without one. */
    val tapReading: ClockReading?
        get() = if (tapWallMillis > 0L && tapElapsedMillis > 0L) {
            ClockReading(wallMillis = tapWallMillis, elapsedMillis = tapElapsedMillis, bootCount = tapBootCount)
        } else {
            null
        }
}
