package com.android.feature.letter.util

import com.android.feature.letter.WITA
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone
import com.android.feature.letter.ui.detail.formatDate as formatDetailDate

/**
 * The list card's date pipeline — and the fact that it disagrees with the detail screen's.
 *
 * `parseIsoToMillis` sets `TimeZone.getTimeZone("UTC")` before parsing, then `formatDate(millis)`
 * formats with **no** zone set, i.e. the device's. So a trailing `Z` is honoured on the way in and
 * the instant is re-read locally on the way out — the card shifts by the device offset.
 * `LetterDetailContent`'s `formatDate` parses the very same `yyyy-MM-dd'T'HH:mm:ss.SSS'Z'` pattern
 * with the `Z` as a *literal* and no zone at all, so the detail screen never shifts. The last test
 * here writes that gap down rather than leaving it to be rediscovered.
 *
 * Every date assertion below pins the default zone first: without it these pass on a WITA laptop
 * and fail on a CI node running UTC.
 */
class DateUtilsTest {

    private val systemZone: TimeZone = TimeZone.getDefault()

    @Before
    fun pinZone() = TimeZone.setDefault(WITA)

    @After
    fun restoreZone() = TimeZone.setDefault(systemZone)

    // ---- parseIsoToMillis ----

    @Test
    fun `a full ISO string is read as UTC`() {
        assertEquals(
            Instant.parse("2026-08-27T08:30:00Z").toEpochMilli(),
            DateUtils.parseIsoToMillis("2026-08-27T08:30:00.000Z")
        )
    }

    @Test
    fun `a bare date falls back to the device zone, not UTC`() {
        // The fallback `SimpleDateFormat("yyyy-MM-dd")` never has its zone set, so midnight here
        // is midnight *in WITA* — eight hours off the UTC reading the branch above uses.
        assertEquals(
            LocalDate.of(2026, 8, 27).atStartOfDay(ZoneId.of("Asia/Makassar")).toInstant().toEpochMilli(),
            DateUtils.parseIsoToMillis("2026-08-27")
        )
    }

    @Test
    fun `null, blank and garbage all answer now`() {
        // Not a dash, not zero, not a throw: a letter with no `createdAt` is silently labelled
        // with today's date, and nothing downstream can tell that apart from a letter filed today.
        val before = System.currentTimeMillis()
        val answers = listOf(
            DateUtils.parseIsoToMillis(null),
            DateUtils.parseIsoToMillis(""),
            DateUtils.parseIsoToMillis("   "),
            DateUtils.parseIsoToMillis("bukan tanggal"),
            DateUtils.parseIsoToMillis("27 Agustus 2026"),
        )
        val after = System.currentTimeMillis()

        answers.forEach { assertTrue("expected 'now', got $it", it in before..after) }
    }

    @Test
    fun `an impossible date is rolled forward here, where the detail screen refuses it`() {
        // `parseIsoToMillis` never touches `isLenient`, so month 13 day 45 rolls over into 2027
        // instead of failing — the opposite of the detail formatters, which set `isLenient = false`
        // on every attempt and hand the raw string back untouched.
        val rolled = DateUtils.parseIsoToMillis("2026-13-45T10:00:00.000Z")

        assertEquals("14 Feb 2027", DateUtils.formatDate(rolled))
        assertEquals("2026-13-45", formatDetailDate("2026-13-45"))
    }

    // ---- formatDate ----

    @Test
    fun `a formatted date uses the Indonesian month abbreviation`() {
        assertEquals("27 Agu 2026", DateUtils.formatDate(millisAtWita("2026-08-27T09:00:00")))
        assertEquals("1 Mei 2026", DateUtils.formatDate(millisAtWita("2026-05-01T09:00:00")))
        assertEquals("31 Des 2026", DateUtils.formatDate(millisAtWita("2026-12-31T09:00:00")))
    }

    @Test
    fun `the day is not zero padded`() {
        assertEquals("1 Jan 2026", DateUtils.formatDate(millisAtWita("2026-01-01T09:00:00")))
    }

    @Test
    fun `an instant is formatted in the device zone`() {
        // 20:00Z is 04:00 the next morning in WITA, and that is the date the card shows.
        assertEquals(
            "28 Agu 2026",
            DateUtils.formatDate(Instant.parse("2026-08-27T20:00:00Z").toEpochMilli())
        )
    }

    // ---- the disagreement ----

    @Test
    fun `the same string is one day apart on a card and on the detail screen`() {
        val iso = "2026-08-27T20:00:00.000Z"

        val onTheCard = DateUtils.formatDate(DateUtils.parseIsoToMillis(iso))
        val onTheDetailScreen = formatDetailDate(iso)

        assertEquals("28 Agu 2026", onTheCard)
        assertEquals("27 Agu 2026", onTheDetailScreen)
    }

    @Test
    fun `the two pipelines agree whenever the clock is far enough from midnight`() {
        // The gap is not always visible, which is why it survived: any timestamp whose UTC hour is
        // below 16:00 renders identically on both surfaces for a UTC+8 reader.
        val iso = "2026-08-27T08:30:00.000Z"

        assertEquals(
            DateUtils.formatDate(DateUtils.parseIsoToMillis(iso)),
            formatDetailDate(iso)
        )
    }

    private fun millisAtWita(localDateTime: String): Long =
        java.time.LocalDateTime.parse(localDateTime)
            .atZone(ZoneId.of("Asia/Makassar"))
            .toInstant()
            .toEpochMilli()
}
