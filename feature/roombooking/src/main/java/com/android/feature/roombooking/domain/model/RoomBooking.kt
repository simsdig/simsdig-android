package com.android.feature.roombooking.domain.model

import java.time.LocalDateTime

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
    val canCancel: Boolean get() = status == BookingStatus.PENDING
}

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
