package com.android.feature.calendar.ui.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Everything date-shaped the calendar UI needs, in one place and in Indonesian locale. */
object CalendarDateUtils {

    private val idLocale = Locale("id", "ID")

    /** Sunday-first weekday headers, matching the grid built by [buildMonthGrid]. */
    val weekdayHeaders: List<String> = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")

    private val monthTitleFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", idLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", idLocale)

    /** e.g. "Juli 2026". */
    fun monthTitle(month: YearMonth): String = month.format(monthTitleFormatter)

    /** e.g. "Selasa, 21 Juli 2026". */
    fun fullDate(date: LocalDate): String = date.format(fullDateFormatter)

    /** e.g. "21 Jul 2026". */
    fun shortDate(date: LocalDate): String = date.format(shortDateFormatter)

    /**
     * A fixed 6×7 grid (42 cells) covering [month], Sunday-first. Cells before the 1st and after the
     * last day of the month are null so the caller can render blanks and keep column widths stable.
     */
    fun buildMonthGrid(month: YearMonth): List<LocalDate?> {
        val firstDay = month.atDay(1)
        // Sunday-first column index: SUNDAY(7)%7=0, MONDAY(1)%7=1, ... SATURDAY(6)%7=6.
        val leadingBlanks = firstDay.dayOfWeek.sundayFirstIndex()
        val daysInMonth = month.lengthOfMonth()

        return buildList {
            repeat(leadingBlanks) { add(null) }
            for (day in 1..daysInMonth) add(month.atDay(day))
            while (size < TOTAL_CELLS) add(null)
        }
    }

    private const val TOTAL_CELLS = 42 // 6 weeks × 7 days

    private fun DayOfWeek.sundayFirstIndex(): Int = value % 7
}
