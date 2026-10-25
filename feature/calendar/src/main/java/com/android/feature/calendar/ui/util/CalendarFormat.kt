package com.android.feature.calendar.ui.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object CalendarFormat {

    private val idLocale = Locale("id", "ID")

    private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)
    private val dayWithWeekday = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", idLocale)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", idLocale)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", idLocale)

    val weekdayHeaders: List<String> = DayOfWeek.entries.map {
        it.getDisplayName(TextStyle.SHORT, idLocale).take(WEEKDAY_LABEL_LENGTH)
    }

    fun monthTitle(month: YearMonth): String = month.format(monthTitle)

    fun dayWithWeekday(date: LocalDate): String = date.format(dayWithWeekday)

    fun day(date: LocalDate): String = date.format(dayMonthYear)

    fun range(start: LocalDate, end: LocalDate): String = when {
        start == end -> day(start)
        start.year != end.year -> "${day(start)}$RANGE_DASH${day(end)}"
        start.month != end.month -> "${start.format(dayMonth)}$RANGE_DASH${day(end)}"
        else -> "${start.dayOfMonth}$RANGE_DASH${day(end)}"
    }

    fun weeks(month: YearMonth): List<List<LocalDate?>> {
        val leadingBlanks = month.atDay(1).dayOfWeek.value - 1
        val cells = buildList {
            repeat(leadingBlanks) { add(null) }
            for (day in 1..month.lengthOfMonth()) add(month.atDay(day))
            while (size % DAYS_PER_WEEK != 0) add(null)
        }
        return cells.chunked(DAYS_PER_WEEK)
    }

    private const val RANGE_DASH = " – "
    private const val DAYS_PER_WEEK = 7
    private const val WEEKDAY_LABEL_LENGTH = 3
}
