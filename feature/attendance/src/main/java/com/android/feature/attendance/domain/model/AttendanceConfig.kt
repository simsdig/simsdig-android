package com.android.feature.attendance.domain.model

/** Bootstrap payload from GET /attendance/me/config — everything the day-attendance screen renders. */
data class AttendanceConfig(
    val serverTime: String,
    val timeZone: String,
    /** Today's school-calendar closure, or null on an ordinary day. See [AttendanceHoliday]. */
    val holiday: AttendanceHoliday?,
    val zones: List<AttendanceZone>,
    val slots: List<AttendanceSlot>,
    val reasons: List<AttendanceReason>
)

/**
 * Today's entry from the school calendar, published whenever the calendar closes the day.
 *
 * A holiday removes the obligation server-side, so [AttendanceConfig.slots] comes back empty — which
 * the screen used to read as "no schedule assigned to you", the same words it shows when a slot is
 * genuinely missing. The payload names the day instead, so it is read rather than inferred from an
 * empty list: on 17 Agustus the card says Libur and names the holiday.
 *
 * `slots` is *not* always empty on a holiday — an explicit attendance-calendar override can keep one
 * running — so this is a reason to explain the day, never on its own a reason to hide the punch flow.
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
