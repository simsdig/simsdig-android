package com.android.feature.letter.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class LetterFormatTest {

    @Test
    fun `a relative date reads as today, yesterday, a short day or a full day`() {
        val zone = ZoneId.of("Asia/Jakarta")
        val now = Instant.parse("2026-11-23T08:00:00Z")
        assertEquals("Hari ini 14.09", LetterFormat.relative("2026-11-23T07:09:00Z", now, zone))
        assertEquals("Kemarin", LetterFormat.relative("2026-11-22T03:00:00Z", now, zone))
        assertEquals("10 Nov", LetterFormat.relative("2026-11-10T03:00:00Z", now, zone))
        assertEquals("10 Nov 2025", LetterFormat.relative("2025-11-10T03:00:00Z", now, zone))
        assertEquals("-", LetterFormat.relative(null, now, zone))
    }

    @Test
    fun `a day reads in Indonesian and a date-time keeps its date`() {
        assertEquals("25 Nov 2026", LetterFormat.day("2026-11-25"))
        assertEquals("25 Nov 2026", LetterFormat.day("2026-11-25T23:30:00.000Z"))
        assertEquals("-", LetterFormat.day(null))
        assertEquals("-", LetterFormat.day("kemarin"))
    }

    @Test
    fun `a timestamp is shown in the given zone`() {
        assertEquals("23 Nov 2026, 09.00", LetterFormat.stamp("2026-11-23T01:00:00.000Z", ZoneId.of("Asia/Makassar")))
    }

    @Test
    fun `a zoned day follows the phone's zone, not the UTC date in the string`() {
        val jakarta = ZoneId.of("Asia/Jakarta")
        assertEquals("27 Nov 2026", LetterFormat.zonedDay("2026-11-26T23:00:00.000Z", jakarta))
        assertEquals("26 Nov 2026", LetterFormat.zonedDay("2026-11-26T23:00:00.000Z", ZoneId.of("UTC")))
    }

    @Test
    fun `a zoned day falls back to the plain date when the string has no time`() {
        val jakarta = ZoneId.of("Asia/Jakarta")
        assertEquals("25 Nov 2026", LetterFormat.zonedDay("2026-11-25", jakarta))
        assertEquals("-", LetterFormat.zonedDay(null, jakarta))
        assertEquals("-", LetterFormat.zonedDay("kemarin", jakarta))
    }
}
