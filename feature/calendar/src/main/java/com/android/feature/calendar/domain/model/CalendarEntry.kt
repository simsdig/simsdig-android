package com.android.feature.calendar.domain.model

import java.time.LocalDate

enum class EntryKind { HOLIDAY, EVENT }

data class TargetGroup(val id: String, val name: String)

data class EntryTarget(val allGroups: Boolean, val groups: List<TargetGroup>)

data class CalendarEntry(
    val id: String,
    val kind: EntryKind,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val target: EntryTarget?,
    val hasStarted: Boolean,
) {
    val isSingleDay: Boolean get() = startDate == endDate

    fun covers(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)
}
