package com.android.coreapp.utils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

/**
 * Two helpers with a shared habit: every failure is swallowed, and what comes back instead of a
 * refusal is **now**. That makes `parseIsoToMillis` impossible to tell apart from a successful
 * parse of the current moment, so the tests for the failing inputs assert a bounded window around
 * the call rather than a value.
 *
 * The default zone is pinned as well. The primary parser is forced to UTC, but the fallback is not
 * — a bare `yyyy-MM-dd` is read as local midnight, which is a different instant in Samarinda than
 * on a CI box in UTC.
 */
class DateUtilsTest {

    private val originalZone: TimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Makassar")) // UTC+8
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalZone)
    }

    // ---- the primary parser ----

    @Test
    fun `a full ISO instant is read as UTC, whatever the device is set to`() {
        val expected = Instant.parse("2026-08-27T10:00:00Z").toEpochMilli()

        assertEquals(expected, DateUtils.parseIsoToMillis("2026-08-27T10:00:00.000Z"))
    }

    // ---- the fallback parser ----

    /**
     * A bare date has no time and no zone, so the fallback reads it as local midnight: 2026-08-27
     * in WITA began at 16:00 UTC the day before.
     */
    @Test
    fun `a bare date is read as local midnight, not as UTC midnight`() {
        val expected = Instant.parse("2026-08-26T16:00:00Z").toEpochMilli()

        assertEquals(expected, DateUtils.parseIsoToMillis("2026-08-27"))
    }

    // ---- everything that fails, which all answers "now" ----

    @Test
    fun `a null value answers now`() = assertIsAboutNow { DateUtils.parseIsoToMillis(null) }

    @Test
    fun `an empty value answers now`() = assertIsAboutNow { DateUtils.parseIsoToMillis("") }

    @Test
    fun `a blank value answers now`() = assertIsAboutNow { DateUtils.parseIsoToMillis("   ") }

    @Test
    fun `an unparseable value answers now rather than refusing`() =
        assertIsAboutNow { DateUtils.parseIsoToMillis("kemarin sore") }

    // ---- what the fallback quietly swallows ----

    /**
     * `SimpleDateFormat.parse(String)` stops when the *pattern* runs out and ignores whatever is
     * left of the input. So a stamp the primary parser rejects does not reach the "answers now"
     * branch at all: `yyyy-MM-dd` matches its first ten characters and the time, the offset and the
     * whole rest of it are dropped without a word.
     */
    @Test
    fun `an offset-terminated stamp keeps its date and silently loses its time`() {
        val localMidnight = Instant.parse("2026-08-26T16:00:00Z").toEpochMilli()

        assertEquals(localMidnight, DateUtils.parseIsoToMillis("2026-08-27T18:00:00+08:00"))
    }

    /**
     * The same trap for the shape Core actually sends when the milliseconds happen to be zero.
     * `NotificationTime` accepts `…ss'Z'` as a UTC instant; this helper does not, and turns it into
     * local midnight — eight hours out, with nothing raised.
     */
    @Test
    fun `a Z instant without milliseconds is not one of the two shapes this helper knows`() {
        val localMidnight = Instant.parse("2026-08-26T16:00:00Z").toEpochMilli()

        assertEquals(localMidnight, DateUtils.parseIsoToMillis("2026-08-27T10:00:00Z"))
    }

    // ---- formatting ----

    @Test
    fun `a date is rendered in Indonesian, in the device's own zone`() {
        val instant = Instant.parse("2026-08-27T10:00:00Z").toEpochMilli() // 18:00 WITA

        assertEquals("27 Agu 2026", DateUtils.formatDate(instant))
    }

    /**
     * The same instant, one zone earlier in the day, is still 27 August — but an instant near
     * midnight is not, which is what makes the zone worth pinning at all.
     */
    @Test
    fun `an instant just after local midnight belongs to the local day, not the UTC one`() {
        val justAfterMidnightWita = Instant.parse("2026-08-26T16:30:00Z").toEpochMilli()

        assertEquals("27 Agu 2026", DateUtils.formatDate(justAfterMidnightWita))
    }

    @Test
    fun `a parsed date and a formatted one agree, so a round trip is stable`() {
        val millis = DateUtils.parseIsoToMillis("2026-01-05T00:30:00.000Z") // 08:30 WITA

        assertEquals("5 Jan 2026", DateUtils.formatDate(millis))
    }

    private fun assertIsAboutNow(read: () -> Long) {
        val before = System.currentTimeMillis()
        val actual = read()
        val after = System.currentTimeMillis()

        assertTrue(
            "expected a value inside [$before, $after] but was $actual",
            actual in before..after,
        )
    }
}
