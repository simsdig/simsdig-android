package com.android.feature.roombooking.domain.model

import java.time.LocalDateTime

/**
 * A single room booking (one time window). Created bookings start [BookingStatus.PENDING]; the
 * requester can only cancel while still pending.
 *
 * [status] is the underlying state (also what the list-filter query accepts); [displayStatus] is the
 * richer derived label for the UI (adds ONGOING/COMPLETED/EXPIRED).
 */
data class RoomBooking(
    val id: String,
    val roomId: String,
    val roomName: String,
    val purpose: String,
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
    val status: BookingStatus,
    val displayStatus: BookingDisplayStatus,
    val reviewNote: String?,
    val requestedByName: String?,
) {
    /** A booker may cancel only their own still-pending request. */
    val canCancel: Boolean get() = status == BookingStatus.PENDING
}

/** Underlying booking state. Sent verbatim as the `status` list-filter query value. */
enum class BookingStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED,
    UNKNOWN;

    companion object {
        fun fromApiKey(raw: String?): BookingStatus = when (raw?.trim()?.uppercase()) {
            "PENDING" -> PENDING
            "APPROVED" -> APPROVED
            "REJECTED" -> REJECTED
            "CANCELLED" -> CANCELLED
            else -> UNKNOWN
        }
    }
}

/** Derived, user-facing status used for pills/labels. */
enum class BookingDisplayStatus {
    PENDING,
    APPROVED,
    ONGOING,
    COMPLETED,
    EXPIRED,
    REJECTED,
    CANCELLED,
    UNKNOWN;

    val label: String
        get() = when (this) {
            PENDING -> "Menunggu"
            APPROVED -> "Disetujui"
            ONGOING -> "Berlangsung"
            COMPLETED -> "Selesai"
            EXPIRED -> "Kedaluwarsa"
            REJECTED -> "Ditolak"
            CANCELLED -> "Dibatalkan"
            UNKNOWN -> "-"
        }

    companion object {
        fun fromApiKey(raw: String?): BookingDisplayStatus = when (raw?.trim()?.uppercase()) {
            "PENDING" -> PENDING
            "APPROVED" -> APPROVED
            "ONGOING" -> ONGOING
            "COMPLETED" -> COMPLETED
            "EXPIRED" -> EXPIRED
            "REJECTED" -> REJECTED
            "CANCELLED" -> CANCELLED
            else -> UNKNOWN
        }
    }
}
