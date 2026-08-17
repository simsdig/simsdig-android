package com.android.feature.announcement.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The three pure helpers behind every announcement card: the date under the title, the plain-text
 * excerpt, and the reading-time label.
 *
 * `publishedAt` reaches the app as whatever string the payload carried — the mapper deliberately
 * does not parse it — so this is the only place that decides whether a card reads "16 Agu 2026" or
 * shows the raw `2026-08-16T07:00:00.000Z` to the reader.
 *
 * Every timestamp here is mid-day UTC on purpose: the formatter renders in the device's own zone,
 * and an evening timestamp would fall on a different date on a machine set east of the fixture.
 */
class AnnouncementFormatTest {

    // ---- formatIsoDate ----

    @Test
    fun `the timestamp Core sends is rendered as an Indonesian date`() {
        assertEquals("16 Agu 2026", formatIsoDate("2026-08-16T07:00:00.000Z"))
    }

    /** Every spelling the helper claims to accept, all naming the same day. */
    @Test
    fun `the other ISO spellings are accepted too`() {
        assertEquals("16 Agu 2026", formatIsoDate("2026-08-16T07:00:00Z"))
        assertEquals("16 Agu 2026", formatIsoDate("2026-08-16T14:00:00.000+07:00"))
        assertEquals("16 Agu 2026", formatIsoDate("2026-08-16T14:00:00+07:00"))
        assertEquals("16 Agu 2026", formatIsoDate("2026-08-16T07:00:00"))
    }

    @Test
    fun `a caller may ask for a longer date`() {
        assertEquals("16 Agustus 2026", formatIsoDate("2026-08-16T07:00:00.000Z", "d MMMM yyyy"))
    }

    /**
     * A date the helper cannot read is handed back untouched rather than swallowed. It is not
     * pretty, but a card that shows a raw timestamp still says when it was published; a blank line
     * or a thrown exception says nothing at all.
     */
    @Test
    fun `a timestamp in no known shape is returned as it came`() {
        assertEquals("kemarin", formatIsoDate("kemarin"))
        assertEquals("2026/08/16", formatIsoDate("2026/08/16"))
    }

    /** A row with no `publishedAt` reaches here as the mapper's empty string, and prints nothing. */
    @Test
    fun `an empty timestamp prints nothing rather than a fallback date`() {
        assertEquals("", formatIsoDate(""))
        assertEquals("", formatIsoDate("   "))
    }

    // ---- stripHtml ----

    @Test
    fun `an excerpt is stripped down to the text a card can show`() {
        assertEquals(
            "Sekolah libur pada 27-29 Agustus",
            stripHtml("<p><strong>Sekolah libur</strong> pada 27-29 Agustus</p>"),
        )
    }

    @Test
    fun `a non-breaking space is a space, not the six characters that spell one`() {
        assertEquals("Libur Idul Adha", stripHtml("<p>Libur&nbsp;Idul&nbsp;Adha</p>"))
    }

    @Test
    fun `text with no markup in it is left alone`() {
        assertEquals("Sekolah libur", stripHtml("  Sekolah libur  "))
        assertEquals("", stripHtml(""))
    }

    // ---- estimateReadingTime ----

    @Test
    fun `the reading time counts words, not markup`() {
        val body = "<p>" + (1..400).joinToString(" ") { "kata" } + "</p>"

        assertEquals("2 mnt baca", estimateReadingTime(body))
    }

    /** Rounded up, so a page and a half of text is never advertised as one minute. */
    @Test
    fun `a part-minute counts as a whole one`() {
        assertEquals("2 mnt baca", estimateReadingTime((1..201).joinToString(" ") { "kata" }))
    }

    /**
     * An announcement of two sentences still takes a moment to read, and "0 mnt baca" would be an
     * odd thing to print under one.
     */
    @Test
    fun `an article too short to measure still reads as a minute`() {
        assertEquals("1 mnt baca", estimateReadingTime("<p>Sekolah libur.</p>"))
        assertEquals("1 mnt baca", estimateReadingTime(""))
    }
}
