package com.android.feature.calendar.navigation

import com.android.feature.calendar.ui.form.parsePickedDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CalendarRoutesTest {

    @Test
    fun `the form route carries the date, and the entry id only when editing`() {
        assertEquals("calendar/form?date=2026-12-25", CalendarRoutes.entryForm(null, LocalDate.of(2026, 12, 25)))
        assertEquals("calendar/form?date=2026-12-25&entryId=e-1", CalendarRoutes.entryForm("e-1", LocalDate.of(2026, 12, 25)))
    }

    @Test
    fun `the calendar route carries a date when there is one, and is the bare route otherwise`() {
        assertEquals("calendar?date=2026-12-25", CalendarRoutes.calendar(LocalDate.of(2026, 12, 25)))
        assertEquals(CalendarRoutes.CALENDAR_BASE, CalendarRoutes.calendar(null))
    }

    @Test
    fun `a route date reads back, and a missing or malformed one is no date`() {
        assertEquals(LocalDate.of(2026, 12, 25), CalendarRoutes.parseDate("2026-12-25"))
        assertNull(CalendarRoutes.parseDate(null))
        assertNull(CalendarRoutes.parseDate(""))
        assertNull(CalendarRoutes.parseDate("2026-02-30"))
    }

    /** DatePickerField formats in the device locale; an Arabic one writes its own digits. */
    @Test
    fun `a picked date reads back whatever digits the device locale wrote it in`() {
        assertEquals(LocalDate.of(2026, 10, 4), parsePickedDate("2026-10-04"))
        assertEquals(LocalDate.of(2026, 10, 4), parsePickedDate("٢٠٢٦-١٠-٠٤"))
        assertEquals(LocalDate.of(2026, 10, 4), parsePickedDate("۲۰۲۶-۱۰-۰۴"))
        assertNull(parsePickedDate("bukan tanggal"))
    }
}
