package com.android.feature.attendance.domain.model

enum class SlotKind {
    DAILY, PRAYER;

    companion object {
        fun fromString(value: String?): SlotKind =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: DAILY
    }
}

/** What the app should offer right now for a slot — decided by the server, never re-derived client-side. */
enum class SlotState {
    CHECK_IN, CHECK_OUT, DONE, CLOSED, NOT_OPEN;

    companion object {
        fun fromString(value: String?): SlotState =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: NOT_OPEN
    }
}

enum class AttendanceOutcome {
    PENDING, PRESENT, PERMIT, ABSENT;

    /**
     * How this verdict reads to the person it belongs to.
     *
     * Sakit is a reason rather than an outcome, and every reason whose effect is `COUNTS_PERMIT`
     * folds into [PERMIT] without being broken down — so "Izin" stands for all of them, and no
     * client could tell them apart here even if it tried. The enum and the API stay English; only
     * the label is Indonesian.
     */
    val label: String
        get() = when (this) {
            PENDING -> "Menunggu"
            PRESENT -> "Hadir"
            PERMIT -> "Izin"
            ABSENT -> "Alpa"
        }

    companion object {
        fun fromString(value: String?): AttendanceOutcome? =
            entries.find { it.name.equals(value, ignoreCase = true) }
    }
}

enum class PhotoPolicy {
    OPTIONAL, REQUIRED;

    companion object {
        fun fromString(value: String?): PhotoPolicy =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: OPTIONAL
    }
}

/** All times are "HH:mm" in the slot's timezone — display only, the server owns window enforcement via [AttendanceSlot.state]. */
data class SlotWindow(
    val checkInOpenAt: String? = null,
    val startAt: String? = null,
    val checkInCloseAt: String? = null,
    val checkOutOpenAt: String? = null,
    val endAt: String? = null,
    val checkOutCloseAt: String? = null,
    val lateToleranceMinutes: Int = 0,
    val earlyLeaveToleranceMinutes: Int = 0
)

/** One attendance obligation for today, with the server-decided action ([state]) and verdict-so-far ([outcome]). */
data class AttendanceSlot(
    val slotId: String,
    val code: String,
    val label: String,
    val kind: SlotKind,
    val requiresCheckOut: Boolean,
    val requiresGeofence: Boolean,
    val photoPolicy: PhotoPolicy,
    val window: SlotWindow,
    val state: SlotState,
    val outcome: AttendanceOutcome?,
    val checkInAt: String?,
    val checkOutAt: String?
)
