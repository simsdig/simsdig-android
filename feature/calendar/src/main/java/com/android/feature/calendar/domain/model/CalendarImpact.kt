package com.android.feature.calendar.domain.model

/**
 * The day statuses a calendar change can hold or release, in the order Core lists them. The
 * attendance feature has its own copy; a feature cannot read another's model, and this one only
 * needs the names.
 */
enum class AttendanceStatus {
    PRESENT, OFFICIAL_DUTY, DISPENSATION, LEAVE, EXCUSED, SICK, ABSENT;

    companion object {
        fun from(raw: String?): AttendanceStatus? = entries.find { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class StatusCount(val status: AttendanceStatus, val count: Int)

/**
 * What a change to the calendar would do to attendance (KB SG-A-17 rule 19). People who have not
 * checked in yet are counted on neither side.
 */
data class CalendarImpact(
    /** The change moves who is on holiday on today or a past date. */
    val touchesPastOrToday: Boolean,
    /** The change takes somebody off a holiday that has started; the save will be refused. */
    val liftsStartedHoliday: Boolean,
    /** A holiday the change adds starts today, so it can no longer be cancelled once saved. */
    val startsToday: Boolean,
    /** Statuses deleted because their date becomes a holiday, non-zero only, in [AttendanceStatus] order. */
    val held: List<StatusCount>,
    /**
     * The statuses people get back because their date stops being a holiday, non-zero only, in
     * [AttendanceStatus] order. Alfa among them is everybody with nothing to show for a past date.
     */
    val released: List<StatusCount>,
    /** Saving needs the manager's explicit yes. */
    val requiresConfirmation: Boolean,
) {
    val heldTotal: Int get() = held.sumOf { it.count }

    val releasedTotal: Int get() = released.sumOf { it.count }

    val releasedAbsent: Int get() = released.firstOrNull { it.status == AttendanceStatus.ABSENT }?.count ?: 0
}
