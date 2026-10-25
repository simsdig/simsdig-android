package com.android.feature.calendar.domain.model

import java.time.LocalDate
import java.time.YearMonth

/**
 * The server answers every entry overlapping the range, so a Libur spanning two months must mark its
 * dates in whichever month is on screen.
 */

fun kindsByDate(entries: List<CalendarEntry>, month: YearMonth): Map<LocalDate, Set<EntryKind>> {
    val first = month.atDay(1)
    val last = month.atEndOfMonth()
    val kinds = mutableMapOf<LocalDate, MutableSet<EntryKind>>()
    entries.forEach { entry ->
        var date = maxOf(entry.startDate, first)
        val end = minOf(entry.endDate, last)
        while (!date.isAfter(end)) {
            kinds.getOrPut(date) { mutableSetOf() } += entry.kind
            date = date.plusDays(1)
        }
    }
    return kinds
}

fun entriesOn(entries: List<CalendarEntry>, date: LocalDate): List<CalendarEntry> =
    entries.filter { it.covers(date) }
