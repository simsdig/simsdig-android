package com.android.feature.letter.ui.detail

import com.android.feature.letter.WITA
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.ui.components.LetterStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

/**
 * The detail screen's own formatters, now that they live in a file a test can reach.
 *
 * They used to be `private` top-level functions inside `LetterDetailContent.kt`, which in Kotlin
 * means file-private: nothing in the package could call them, so 52 lines of branching sat at zero
 * coverage next to the Compose tree that hid them. `LetterDetailFormatters.kt` is the same code
 * moved verbatim and marked `internal` — the `DirectoryDetailSections.kt` precedent.
 *
 * Two rules run through all three date functions. Every attempt sets `isLenient = false`, so an
 * impossible date is refused rather than rolled forward; and the trailing `Z` in the two ISO
 * patterns is a **literal**, with no zone set anywhere, so the wall clock in the string is the wall
 * clock on the screen. The zone is pinned below anyway — a test that did not would be asserting the
 * absence of a shift it never risked.
 */
class LetterDetailFormattersTest {

    private val systemZone: TimeZone = TimeZone.getDefault()

    @Before
    fun pinZone() = TimeZone.setDefault(WITA)

    @After
    fun restoreZone() = TimeZone.setDefault(systemZone)

    // ---- mapStatus, the detail-screen copy ----

    @Test
    fun `every status the server sends has a badge`() {
        assertEquals(LetterStatus.PENDING, mapStatus("PENDING"))
        assertEquals(LetterStatus.PROCESS, mapStatus("PROCESS"))
        assertEquals(LetterStatus.APPROVED, mapStatus("APPROVED"))
        assertEquals(LetterStatus.REJECTED, mapStatus("REJECTED"))
        assertEquals(LetterStatus.REVISION, mapStatus("REVISION"))
        assertEquals(LetterStatus.CANCELLED, mapStatus("CANCELLED"))
    }

    @Test
    fun `status matching ignores case`() {
        assertEquals(LetterStatus.REVISION, mapStatus("revision"))
        assertEquals(LetterStatus.CANCELLED, mapStatus("Cancelled"))
    }

    @Test
    fun `an unknown status falls back to Menunggu`() {
        // Same fallback as `LetterUiMapper.mapStatus`, and deliberately asserted twice: they are
        // two separate copies of one six-way `when`, free to drift apart.
        assertEquals(LetterStatus.PENDING, mapStatus("ESCALATED"))
        assertEquals(LetterStatus.PENDING, mapStatus(""))
        assertEquals(LetterStatus.PENDING, mapStatus(null))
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
    fun `all four accepted timestamp shapes render the same moment`() {
        listOf(
            "2026-08-27T08:30:00.000Z",
            "2026-08-27T08:30:00Z",
            "2026-08-27T08:30:00",
            "2026-08-27 08:30:00",
        ).forEach { input ->
            assertEquals(input, "27 Agu, 08:30", formatTimestamp(input))
        }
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
    fun `a timestamp shows the wall clock in the string`() {
        assertEquals("27 Agu, 20:00", formatTimestamp("2026-08-27T20:00:00.000Z"))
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
