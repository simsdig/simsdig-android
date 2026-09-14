package com.android.feature.roombooking.ui.components

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import java.util.TimeZone

/**
 * The Indonesian date/time copy on booking cards and the detail sheet.
 *
 * The abbreviations are the JDK's CLDR data for `id-ID`, not strings this app owns, so they are
 * asserted literally: that is the only way a JDK upgrade that renames a month shows up as a failing
 * test rather than as a screenshot nobody looks at twice.
 */
class BookingFormatTest {

    private val systemLocale: Locale = Locale.getDefault()
    private val systemZone: TimeZone = TimeZone.getDefault()

    /** 2026-07-25 is a Saturday — the weekday is half of what `date` renders. */
    private val saturday = LocalDate.of(2026, 7, 25)

    @Before
    fun pinEnvironment() {
        // The formatters carry Locale("id","ID") of their own; a foreign device locale must not
        // reach the output, and neither must the device's zone (every value here is local already).
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Makassar"))
    }

    @After
    fun restoreEnvironment() {
        Locale.setDefault(systemLocale)
        TimeZone.setDefault(systemZone)
    }

    // ---------- date / time ----------

    @Test
    fun `a date-time renders with its Indonesian weekday and month`() {
        assertEquals("Sab, 25 Jul 2026", BookingFormat.date(saturday.atTime(8, 0)))
    }

    @Test
    fun `a time is the clock alone, zero-padded`() {
        assertEquals("08:00", BookingFormat.time(saturday.atTime(8, 0)))
        assertEquals("00:05", BookingFormat.time(saturday.atTime(0, 5)))
        assertEquals("23:59", BookingFormat.time(saturday.atTime(23, 59)))
        // Seconds never reach the screen.
        assertEquals("08:00", BookingFormat.time(LocalDateTime.of(2026, 7, 25, 8, 0, 45)))
    }

    @Test
    fun `every weekday has its own Indonesian abbreviation`() {
        val week = (0L..6L).map { BookingFormat.date(saturday.plusDays(it + 1).atTime(8, 0)).take(3) }

        assertEquals(listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"), week)
    }

    @Test
    fun `every month has its own Indonesian abbreviation`() {
        val months = (1..12).map { month ->
            BookingFormat.friendlyDateCompact(LocalDate.of(2026, month, 1).toString()).removePrefix("01 ").take(3)
        }

        assertEquals(
            listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"),
            months,
        )
    }

    // ---------- friendlyDate / friendlyDateCompact ----------

    @Test
    fun `an ISO date becomes the long Indonesian form`() {
        assertEquals("Sab, 25 Jul 2026", BookingFormat.friendlyDate("2026-07-25"))
    }

    @Test
    fun `the compact form drops the weekday so it fits a two-column field`() {
        assertEquals("25 Jul 2026", BookingFormat.friendlyDateCompact("2026-07-25"))
    }

    @Test
    fun `a blank date renders as nothing rather than as a placeholder`() {
        assertEquals("", BookingFormat.friendlyDate(""))
        assertEquals("", BookingFormat.friendlyDate("   "))
        assertEquals("", BookingFormat.friendlyDateCompact(""))
        assertEquals("", BookingFormat.friendlyDateCompact("   "))
    }

    /**
     * A value that will not parse is handed back untouched, so a malformed date reaches the screen
     * looking like data — "not-a-date" in the field where "Sab, 25 Jul 2026" belongs.
     */
    @Test
    fun `a date that cannot be parsed reaches the screen unchanged`() {
        assertEquals("not-a-date", BookingFormat.friendlyDate("not-a-date"))
        assertEquals("2026-13-45", BookingFormat.friendlyDate("2026-13-45"))
        assertEquals("25/07/2026", BookingFormat.friendlyDateCompact("25/07/2026"))
    }

    /** Only a bare `yyyy-MM-dd` is understood; a full timestamp is not what these fields hold. */
    @Test
    fun `a date-time string is not a date and is passed straight through`() {
        assertEquals("2026-07-25T08:00", BookingFormat.friendlyDate("2026-07-25T08:00"))
    }

    // ---------- timeRange ----------

    @Test
    fun `a booking inside one day is just the two clock times`() {
        val range = BookingFormat.timeRange(saturday.atTime(8, 0), saturday.atTime(10, 0))

        assertEquals("08:00 – 10:00", range) // en dash, not a hyphen
        assertFalse("a hyphen would be the wrong glyph", range.contains(" - "))
    }

    /**
     * The long form exists for rows this app did not create: `buildBookingSlots` never crosses
     * midnight, so a booking made here can only ever take the branch above. Anything rendering the
     * branch below came from the web console or from an admin.
     */
    @Test
    fun `a booking that spans days spells both dates out`() {
        val range = BookingFormat.timeRange(saturday.atTime(21, 0), saturday.plusDays(1).atTime(6, 0))

        assertEquals("Sab, 25 Jul 2026 21:00 – Min, 26 Jul 2026 06:00", range)
    }

    @Test
    fun `a range that ends the same minute it starts is still the short form`() {
        assertEquals("08:00 – 08:00", BookingFormat.timeRange(saturday.atTime(8, 0), saturday.atTime(8, 0)))
    }

    /** The device's own locale never leaks in — these formatters carry `id-ID` themselves. */
    @Test
    fun `an American phone still reads Indonesian dates`() {
        assertEquals(Locale.US, Locale.getDefault())

        assertEquals("Sab, 25 Jul 2026", BookingFormat.friendlyDate("2026-07-25"))
        assertEquals("25 Jul 2026", BookingFormat.friendlyDateCompact("2026-07-25"))
    }
}
