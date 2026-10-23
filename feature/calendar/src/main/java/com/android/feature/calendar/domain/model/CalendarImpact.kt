package com.android.feature.calendar.domain.model

/** The attendance feature has its own copy; a feature cannot read another's model. */
enum class AttendanceStatus {
    PRESENT, OFFICIAL_DUTY, DISPENSATION, LEAVE, EXCUSED, SICK, ABSENT;

    companion object {
        fun from(raw: String?): AttendanceStatus? = entries.find { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class StatusCount(val status: AttendanceStatus, val count: Int)

data class CalendarImpact(
    val touchesPastOrToday: Boolean,
    val liftsStartedHoliday: Boolean,
    val startsToday: Boolean,
    val held: List<StatusCount>,
    val released: List<StatusCount>,
    val requiresConfirmation: Boolean,
) {
    val heldTotal: Int get() = held.sumOf { it.count }

    val releasedTotal: Int get() = released.sumOf { it.count }

    val releasedAbsent: Int get() = released.firstOrNull { it.status == AttendanceStatus.ABSENT }?.count ?: 0
}
