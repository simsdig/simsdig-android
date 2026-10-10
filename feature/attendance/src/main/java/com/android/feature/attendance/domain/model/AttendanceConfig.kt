package com.android.feature.attendance.domain.model

/** Bootstrap payload from GET /attendance/me/config — everything the day-attendance screen renders. */
data class AttendanceConfig(
    val serverTime: String,
    val timeZone: String,
    /** Today's school-calendar closure, or null on an ordinary day. See [AttendanceHoliday]. */
    val holiday: AttendanceHoliday?,
    val zones: List<AttendanceZone>,
    /** At most one entry: the caller's group today, and only when it owes attendance today. */
    val slots: List<AttendanceSlot>,
    /**
     * What this caller may fill for themselves, already narrowed to their roles by the server — a
     * student never gets Dinas Luar or Cuti here. Empty for a server that predates SG-104.
     */
    val submittableStatuses: List<SubmittableStatus> = emptyList(),
    /** Whether a check-out is accepted with no check-in behind it. The slot state already accounts for it. */
    val allowCheckOutWithoutCheckIn: Boolean = false
)

/**
 * Today's entry from the school calendar, published whenever the calendar closes the day.
 *
 * A holiday removes the obligation server-side for a group that follows the calendar, so
 * [AttendanceConfig.slots] comes back empty — which the screen used to read as "no schedule assigned
 * to you". The payload names the day instead, so it is read rather than inferred from an empty list:
 * on 17 Agustus the card says Libur and names the holiday.
 *
 * `slots` is *not* always empty on a holiday — a group that does not follow the calendar (a guard)
 * keeps its schedule — so this is a reason to explain the day, never on its own a reason to hide the
 * punch flow.
 */
data class AttendanceHoliday(
    /** Plain `YYYY-MM-DD`, exactly as sent — nothing on this screen parses it. */
    val date: String,
    val kind: HolidayKind,
    /** The holiday's own name, e.g. "Hari Kemerdekaan RI". */
    val title: String
)

enum class HolidayKind {
    NATIONAL_HOLIDAY, SCHOOL_HOLIDAY, UNKNOWN;

    /** How the kind reads under the holiday's own title. */
    val label: String
        get() = when (this) {
            NATIONAL_HOLIDAY -> "Libur nasional"
            SCHOOL_HOLIDAY -> "Libur sekolah"
            UNKNOWN -> "Hari libur"
        }

    companion object {
        fun fromString(value: String?): HolidayKind =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: UNKNOWN
    }
}
