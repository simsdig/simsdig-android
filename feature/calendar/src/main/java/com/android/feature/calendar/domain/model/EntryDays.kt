package com.android.feature.calendar.domain.model

import java.time.LocalDate
import java.time.YearMonth

/*
 * Turning ranges into dates. The server answers every entry that overlaps the asked range, so a
 * Libur from 21 December to 2 January arrives with both months and has to mark each of its dates
 * in whichever month is on screen.
 */

/** The kinds present on each date of [month], for the grid's dots. A date with no entry is absent. */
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

/**
 * The entries covering [date], in the order the server sent them (by start date, then creation),
 * which is the order the list under the month shows.
 */
fun entriesOn(entries: List<CalendarEntry>, date: LocalDate): List<CalendarEntry> =
    entries.filter { it.covers(date) }
