package com.android.feature.letter.ui.detail

import com.android.feature.letter.WITA
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.request.Appointment
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

private val WIB: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
private val WIT: TimeZone = TimeZone.getTimeZone("Asia/Jayapura")

/**
 * The detail screen's own formatters, now that they live in a file a test can reach.
 *
 * They used to be `private` top-level functions inside `LetterDetailContent.kt`, which in Kotlin
 * means file-private: nothing in the package could call them, so 52 lines of branching sat at zero
 * coverage next to the Compose tree that hid them. `LetterDetailFormatters.kt` is the same code
 * moved verbatim and marked `internal` — the `DirectoryDetailSections.kt` precedent.
 *
 * Every attempt in all three date functions is strict (`isLenient = false` in `formatDate` and
 * `formatTime`, a strict java.time parser in `formatTimestamp`), so an impossible date is refused
 * rather than rolled forward. In `formatDate` and `formatTime` the trailing `Z` in the two
 * ISO patterns is a **literal**, with no zone set anywhere, so the wall clock of a period date is the
 * wall clock on the screen. `formatTimestamp` is the exception since SG-702: a Riwayat Status entry
 * is a moment, so its `Z` is UTC and the screen shows the phone's clock. The zone is pinned below,
 * so both the shift and its absence are asserted against a zone that differs from UTC.
 */
class LetterDetailFormattersTest {

    private val systemZone: TimeZone = TimeZone.getDefault()

    @Before
    fun pinZone() = TimeZone.setDefault(WITA)

    @After
    fun restoreZone() = TimeZone.setDefault(systemZone)

    // ---- appointment ----

    @Test
    fun `an appointment day reads as the weekday and the full date`() {
        assertEquals("Jumat, 20 November 2026", formatAppointmentDate("2026-11-20"))
    }

    @Test
    fun `an appointment day that is not a date is shown as sent, a blank one as a dash`() {
        assertEquals("segera", formatAppointmentDate("segera"))
        assertEquals("-", formatAppointmentDate(null))
        assertEquals("-", formatAppointmentDate(" "))
    }

    @Test
    fun `the appointment hours carry the school's zone`() {
        val appointment = Appointment(date = "2026-11-20", startTime = "08:00", endTime = "11:00", bring = "Ijazah asli")
        assertEquals("08:00\u201311:00 WITA", appointmentTimeRange(appointment))
    }

    @Test
    fun `the type lookup is the shared one`() {
        assertEquals(LetterType.EXIT_PERMIT, mapLetterType("EXIT_PERMIT"))
        assertEquals(LetterType.DISPENSATION, mapLetterType("dispensation"))
        assertEquals(LetterType.CUSTOM, mapLetterType(null))
        assertEquals(LetterType.CUSTOM, mapLetterType("SURAT_SAKTI"))
    }

    // ---- formatDate: the seven accepted shapes ----

    @Test
    fun `all seven accepted date shapes render the same day`() {
        listOf(
            "2026-08-27T08:30:00.000Z",
            "2026-08-27T08:30:00Z",
            "2026-08-27T08:30:00",
            "2026-08-27 08:30:00",
            "2026-08-27",
            "27/08/2026",
            "27-08-2026",
        ).forEach { input ->
            assertEquals(input, "27 Agu 2026", formatDate(input))
        }
    }

    @Test
    fun `a date the seven shapes do not accept is handed back unchanged`() {
        // Better a raw ISO string on screen than a confidently wrong date.
        assertEquals("27 Agustus 2026", formatDate("27 Agustus 2026"))
        assertEquals("bukan tanggal", formatDate("bukan tanggal"))
        assertEquals("2026/08/27", formatDate("2026/08/27"))
    }

    @Test
    fun `an impossible date is refused rather than rolled forward`() {
        // `isLenient = false` on every attempt. A lenient parse would answer "14 Feb 2027" here,
        // which is what `DateUtils.parseIsoToMillis` actually does — see DateUtilsTest.
        assertEquals("2026-13-45", formatDate("2026-13-45"))
        assertEquals("2026-02-30", formatDate("2026-02-30"))
    }

    @Test
    fun `a missing date is a dash`() {
        assertEquals("-", formatDate(null))
        assertEquals("-", formatDate(""))
        assertEquals("-", formatDate("   "))
    }

    @Test
    fun `the trailing Z is read as a literal, so the day never shifts`() {
        // 20:00Z is past midnight in WITA. The list card says the 28th for this string; the detail
        // screen says the 27th, because it never applies the offset.
        assertEquals("27 Agu 2026", formatDate("2026-08-27T20:00:00.000Z"))
    }

    // ---- formatTimestamp ----

    @Test
    fun `a timestamp with a zone is shown on the phone's clock`() {
        // 00:30 UTC is 08:30 WITA, with or without milliseconds, and so is 08:30 at +08:00.
        listOf(
            "2026-08-27T00:30:00.000Z",
            "2026-08-27T00:30:00Z",
            "2026-08-27T08:30:00.000+08:00",
            "2026-08-27T08:30:00+08:00",
        ).forEach { input ->
            assertEquals(input, "27 Agu, 08:30", formatTimestamp(input))
        }
    }

    @Test
    fun `a timestamp keeps its zone whatever its fraction of a second`() {
        // SimpleDateFormat's SSS refused six digits and fell back to a pattern with no zone, so a
        // server sending microseconds would have shown the UTC 09:54 again.
        listOf(
            "2026-12-07T09:54:00.5Z",
            "2026-12-07T09:54:00.000000Z",
            "2026-12-07T09:54:00.123456Z",
            "2026-12-07T09:54:00.123456789Z",
            "2026-12-07T17:54:00.123456+08:00",
        ).forEach { input ->
            assertEquals(input, "7 Des, 17:54", formatTimestamp(input))
        }
    }

    @Test
    fun `an offset written without a colon is still read as a zone`() {
        assertEquals("7 Des, 17:54", formatTimestamp("2026-12-07T17:54:00+0800"))
        assertEquals("7 Des, 17:54", formatTimestamp("2026-12-07T16:54:00.000+0700"))
    }

    @Test
    fun `a timestamp with no zone keeps the wall clock in the string`() {
        // Nothing says which zone these are in, so there is nothing to convert.
        listOf(
            "2026-08-27T08:30:00",
            "2026-08-27T08:30:00.000",
            "2026-08-27 08:30:00",
        ).forEach { input ->
            assertEquals(input, "27 Agu, 08:30", formatTimestamp(input))
        }
    }

    @Test
    fun `a timestamp with something after its zone is handed back unchanged`() {
        // The whole string has to be a timestamp, so a stray suffix is not quietly dropped.
        assertEquals("2026-12-07T09:54:00Z[UTC]x", formatTimestamp("2026-12-07T09:54:00Z[UTC]x"))
        assertEquals("2026-12-07T09:54:00 WITA", formatTimestamp("2026-12-07T09:54:00 WITA"))
    }

    @Test
    fun `a bare date has no clock to show, so it is handed back unchanged`() {
        // The date-only and slash shapes `formatDate` accepts are deliberately absent here.
        assertEquals("2026-08-27", formatTimestamp("2026-08-27"))
        assertEquals("27/08/2026", formatTimestamp("27/08/2026"))
    }

    @Test
    fun `a missing timestamp is an empty string, not a dash`() {
        // The timeline drops the line entirely rather than rendering a dash next to the status.
        assertEquals("", formatTimestamp(null))
        assertEquals("", formatTimestamp(""))
        assertEquals("", formatTimestamp("   "))
    }

    @Test
    fun `a request sent at 17 54 WITA shows 17 54, not the UTC 09 54`() {
        // SG-702: the server stores the moment in UTC, and Diajukan showed it as if it were local.
        assertEquals("7 Des, 17:54", formatTimestamp("2026-12-07T09:54:00.000Z"))
    }

    @Test
    fun `the same moment follows the phone into WIB and WIT`() {
        TimeZone.setDefault(WIB)
        assertEquals("7 Des, 16:54", formatTimestamp("2026-12-07T09:54:00.000Z"))
        TimeZone.setDefault(WIT)
        assertEquals("7 Des, 18:54", formatTimestamp("2026-12-07T09:54:00.000Z"))
    }

    @Test
    fun `an entry made between midnight and 07 59 WITA keeps its own day`() {
        // 16:30Z on the 6th is 00:30 on the 7th in WITA, and 23:59Z on the 6th is 07:59 on the 7th.
        assertEquals("7 Des, 00:30", formatTimestamp("2026-12-06T16:30:00.000Z"))
        assertEquals("7 Des, 07:59", formatTimestamp("2026-12-06T23:59:00.000Z"))
        // 16:00Z is exactly midnight WITA, the first moment of the new day.
        assertEquals("7 Des, 00:00", formatTimestamp("2026-12-06T16:00:00.000Z"))
    }

    @Test
    fun `an impossible timestamp is handed back unchanged`() {
        assertEquals("2026-02-30T10:00:00.000Z", formatTimestamp("2026-02-30T10:00:00.000Z"))
        assertEquals("2026-12-07T25:00:00Z", formatTimestamp("2026-12-07T25:00:00Z"))
    }

    @Test
    fun `period dates still read the Z as a literal next to a history timestamp`() {
        // The SG-702 fix is confined to formatTimestamp. The same string still gives the period's own
        // day and clock, which LetterReviseViewModel round-trips.
        val value = "2026-08-27T20:00:00.000Z"
        assertEquals("28 Agu, 04:00", formatTimestamp(value))
        assertEquals("27 Agu 2026", formatDate(value))
        assertEquals("20:00", formatTime(value))
    }

    // ---- formatTime ----

    @Test
    fun `all four accepted time shapes render the same clock`() {
        listOf(
            "2026-08-27T08:30:00.000Z",
            "2026-08-27T08:30:00Z",
            "2026-08-27T08:30:00",
            "2026-08-27 08:30:00",
        ).forEach { input ->
            assertEquals(input, "08:30", formatTime(input))
        }
    }

    @Test
    fun `the hour is zero padded`() {
        assertEquals("07:05", formatTime("2026-08-27T07:05:00.000Z"))
        assertEquals("23:59", formatTime("2026-08-27T23:59:00.000Z"))
    }

    @Test
    fun `a value with no clock in it is a dash, not the raw string`() {
        // The one fall-through that differs: echoing an ISO string back into a "Waktu" row would
        // say nothing, so this one gives up visibly.
        assertEquals("-", formatTime("2026-08-27"))
        assertEquals("-", formatTime("bukan tanggal"))
        assertEquals("-", formatTime("2026-13-45T10:00:00.000Z"))
    }

    @Test
    fun `a missing time is a dash`() {
        assertEquals("-", formatTime(null))
        assertEquals("-", formatTime(""))
        assertEquals("-", formatTime("   "))
    }
}
