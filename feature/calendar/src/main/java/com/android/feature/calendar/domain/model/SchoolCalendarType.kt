package com.android.feature.calendar.domain.model

/**
 * Kind of a school-calendar entry, mirroring the backend `SchoolCalendarType` enum (CR-154).
 *
 * Holidays ([NATIONAL_HOLIDAY], [SCHOOL_HOLIDAY]) block clock-in and are excluded from working-day
 * recaps; [EVENT] days run normally. [OTHER] is a defensive fallback for any value the API adds
 * later so an unknown type never drops an entry.
 */
enum class SchoolCalendarType {
    NATIONAL_HOLIDAY,
    SCHOOL_HOLIDAY,
    EVENT,
    OTHER;

    /** True for the two holiday kinds — used to pick the "libur" marker/pill styling. */
    val isHoliday: Boolean get() = this == NATIONAL_HOLIDAY || this == SCHOOL_HOLIDAY

    /** Human label (Indonesian) for pills and the legend. */
    val label: String
        get() = when (this) {
            NATIONAL_HOLIDAY -> "Libur Nasional"
            SCHOOL_HOLIDAY -> "Libur Sekolah"
            EVENT -> "Acara"
            OTHER -> "Lainnya"
        }

    companion object {
        /** Maps the raw API string (any case) to a type; unknown/null -> [OTHER]. */
        fun fromApiKey(raw: String?): SchoolCalendarType = when (raw?.trim()?.uppercase()) {
            "NATIONAL_HOLIDAY" -> NATIONAL_HOLIDAY
            "SCHOOL_HOLIDAY" -> SCHOOL_HOLIDAY
            "EVENT" -> EVENT
            else -> OTHER
        }
    }
}
