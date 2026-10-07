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

/**
 * A day's status (KB SG-A-12 rule 24), plus [PENDING] for a day that is still running with nothing
 * on record ("Belum Presensi", rule 22).
 *
 * Izin, Sakit, Cuti, Dinas Luar and Dispensasi used to fold into one `PERMIT` bucket (or into
 * `PRESENT`), so no screen could tell a sick day from a leave day. SG-104 made each its own stored
 * value; the enum and the API stay English, and [label] carries the server's own words
 * (`ATTENDANCE_STATUS_LABELS` in Core), so a status reads the same here as on the web.
 */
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

    /** Declared by somebody — the person, a letter or an admin — rather than decided by punches. */
    val isDeclared: Boolean
        get() = this == OFFICIAL_DUTY || this == DISPENSATION || this == LEAVE || this == EXCUSED || this == SICK

    companion object {
        fun fromString(value: String?): AttendanceOutcome? =
            entries.find { it.name.equals(value, ignoreCase = true) }
    }
}

/**
 * Who set a day's status, highest first: [ADMIN], [LETTER], [SELF], [TAP] (KB SG-A-12 rule 87).
 * A check-in turns a [SELF] day back into a [TAP] one; a [LETTER] day does not move.
 */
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

/** All times are "HH:mm" in the school's timezone — display only, the server owns window enforcement via [AttendanceSlot.state]. */
data class SlotWindow(
    val checkInOpenAt: String? = null,
    val startAt: String? = null,
    val checkInCloseAt: String? = null,
    val checkOutOpenAt: String? = null,
    val endAt: String? = null,
    val checkOutCloseAt: String? = null,
    val lateToleranceMinutes: Int = 0,
    val earlyLeaveToleranceMinutes: Int = 0,
    /**
     * How often this schedule asks for a periodic tap between [startAt] and [endAt] (KB SG-A-12
     * rules 17 and 90), or null when it asks for none.
     *
     * NOT in the published `/me/config` contract yet: Core reads `periodicTapIntervalMinutes` off the
     * schedule window internally (`AttendanceScheduleExtras`), but no column stores it and
     * `toSelfWindow` does not send it, so every periodic tap is refused with E-170070 today (Core
     * spec, Known gaps). The app reads the server's own name for it, so the day the server sends it
     * the periodic tap turns on here with no release; until then this is always null and nothing
     * periodic is shown.
     */
    val periodicTapIntervalMinutes: Int? = null
)

/** One of a group's schedules for the day (a shift). A group may have several, never overlapping. */
data class AttendanceSchedule(
    val scheduleId: String,
    val window: SlotWindow,
    /** False when the check-in alone settles the day: no Pulang row, no check-out. */
    val requiresCheckOut: Boolean = true,
    val requiresGeofence: Boolean = true,
    val photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL
)

/**
 * The caller's attendance group today, with the server-decided action ([state]) and verdict so far
 * ([outcome]).
 *
 * The contract still calls it a slot: [slotId] is the group id, and [window] is the schedule in
 * force right now — the one the day's first tap fell in, else the one whose range holds the current
 * minute, else the next to open. [schedules] lists every schedule of the day, so a day with a
 * morning and an evening shift can show both.
 */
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
    /** The schedule [window] describes. Blank from a server that predates groups. */
    val scheduleId: String = "",
    val schedules: List<AttendanceSchedule> = emptyList()
)
