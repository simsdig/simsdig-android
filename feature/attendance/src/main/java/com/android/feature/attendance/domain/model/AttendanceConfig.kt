package com.android.feature.attendance.domain.model

data class AttendanceConfig(
    val serverTime: String,
    val timeZone: String,
    val holiday: AttendanceHoliday?,
    val zones: List<AttendanceZone>,
    val slots: List<AttendanceSlot>,
    /** Already narrowed to the caller's roles by the server. */
    val submittableStatuses: List<SubmittableStatus> = emptyList(),
    val allowCheckOutWithoutCheckIn: Boolean = false
)

data class AttendanceHoliday(
    val date: String,
    val kind: HolidayKind,
    val title: String
)

enum class HolidayKind {
    NATIONAL_HOLIDAY, SCHOOL_HOLIDAY, UNKNOWN;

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
