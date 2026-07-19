package com.android.feature.calendar.domain.model

import java.time.LocalDate

/**
 * A single school-calendar entry (a holiday or an event) on a given [date].
 *
 * [appliesToRoles] carries the raw role keys the entry applies to (e.g. "STUDENT", "TEACHER");
 * empty means it applies to everyone.
 */
data class CalendarEntry(
    val id: String,
    val date: LocalDate,
    val type: SchoolCalendarType,
    val title: String,
    val description: String?,
    val appliesToRoles: List<String>,
)
