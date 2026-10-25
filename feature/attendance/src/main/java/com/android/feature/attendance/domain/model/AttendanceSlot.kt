package com.android.feature.attendance.domain.model

enum class SlotKind {
    DAILY, PRAYER;

    companion object {
        fun fromString(value: String?): SlotKind =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: DAILY
    }
}

enum class SlotState {
    CHECK_IN, CHECK_OUT, DONE, CLOSED, NOT_OPEN;

    companion object {
        fun fromString(value: String?): SlotState =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: NOT_OPEN
    }
}

enum class AttendanceOutcome {
    PENDING, PRESENT, OFFICIAL_DUTY, DISPENSATION, LEAVE, EXCUSED, SICK, ABSENT;

    val label: String
        get() = when (this) {
            PENDING -> "Belum Presensi"
            PRESENT -> "Hadir"
            OFFICIAL_DUTY -> "Dinas Luar"
            DISPENSATION -> "Dispensasi"
            LEAVE -> "Cuti"
            EXCUSED -> "Izin"
            SICK -> "Sakit"
            ABSENT -> "Alfa"
        }

    val isDeclared: Boolean
        get() = this == OFFICIAL_DUTY || this == DISPENSATION || this == LEAVE || this == EXCUSED || this == SICK

    companion object {
        fun fromString(value: String?): AttendanceOutcome? =
            entries.find { it.name.equals(value, ignoreCase = true) }
    }
}

enum class StatusSource {
    TAP, SELF, LETTER, ADMIN, UNKNOWN;

    companion object {
        fun fromString(value: String?): StatusSource =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: UNKNOWN
    }
}

enum class PhotoPolicy {
    OPTIONAL, REQUIRED;

    companion object {
        fun fromString(value: String?): PhotoPolicy =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: OPTIONAL
    }
}

data class SlotWindow(
    val checkInOpenAt: String? = null,
    val startAt: String? = null,
    val checkInCloseAt: String? = null,
    val checkOutOpenAt: String? = null,
    val endAt: String? = null,
    val checkOutCloseAt: String? = null,
    val lateToleranceMinutes: Int = 0,
    val earlyLeaveToleranceMinutes: Int = 0,
    val periodicTapIntervalMinutes: Int? = null
)

data class AttendanceSchedule(
    val scheduleId: String,
    val window: SlotWindow,
    val requiresCheckOut: Boolean = true,
    val requiresGeofence: Boolean = true,
    val photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL
)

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
    val checkOutAt: String?,
    val groupId: String = slotId,
    val scheduleId: String = "",
    val schedules: List<AttendanceSchedule> = emptyList()
)
