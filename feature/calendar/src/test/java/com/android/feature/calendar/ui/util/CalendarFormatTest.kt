package com.android.feature.calendar.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarFormatTest {

    @Test
    fun `a range is as short as it reads unambiguously`() {
        assertEquals("25 Desember 2026", CalendarFormat.range(LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 25)))
        assertEquals("14 – 17 Desember 2026", CalendarFormat.range(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 17)))
        assertEquals(
            "28 Oktober – 3 November 2026",
            CalendarFormat.range(LocalDate.of(2026, 10, 28), LocalDate.of(2026, 11, 3)),
        )
        assertEquals(
            "21 Desember 2026 – 2 Januari 2027",
            CalendarFormat.range(LocalDate.of(2026, 12, 21), LocalDate.of(2027, 1, 2)),
        )
    }

    @Test
    fun `a day reads with its weekday, in Indonesian`() {
        assertEquals("Rabu, 16 Desember 2026", CalendarFormat.dayWithWeekday(LocalDate.of(2026, 12, 16)))
        assertEquals("Desember 2026", CalendarFormat.monthTitle(YearMonth.of(2026, 12)))
    }

    @Test
    fun `the week starts on Senin, as the design draws it`() {
        assertEquals(listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"), CalendarFormat.weekdayHeaders)
    }

    @Test
    fun `December 2026 starts on a Tuesday and needs five weeks`() {
        val weeks = CalendarFormat.weeks(YearMonth.of(2026, 12))

        assertEquals(5, weeks.size)
        assertNull(weeks.first().first())
        assertEquals(LocalDate.of(2026, 12, 1), weeks.first()[1])
        assertEquals(LocalDate.of(2026, 12, 31), weeks.last()[3])
        assertEquals(listOf(null, null, null), weeks.last().drop(4))
    }

    @Test
    fun `a month starting on Senin has no leading blank, and February 2027 fits in four weeks`() {
        val weeks = CalendarFormat.weeks(YearMonth.of(2027, 2))

        assertEquals(4, weeks.size)
        assertEquals(LocalDate.of(2027, 2, 1), weeks.first().first())
    }
}
