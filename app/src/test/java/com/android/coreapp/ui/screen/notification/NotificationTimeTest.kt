package com.android.coreapp.ui.screen.notification

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * How long ago a bell row happened, which is the only thing a bell row is ever asked.
 *
 * `now` is passed in on purpose so every bucket is reachable without waiting for one. The default
 * zone is pinned as well: four of the five accepted patterns carry their own zone, but the fifth —
 * the bare `yyyy-MM-dd'T'HH:mm:ss` — has none and is therefore read in whatever the JVM happens to
 * be set to, which is exactly the kind of thing that passes in Samarinda and fails on a CI box in
 * UTC.
 */
class NotificationTimeTest {

    private val originalZone: TimeZone = TimeZone.getDefault()

    /** UTC+8, the zone the school reckons in. */
    private val wita = TimeZone.getTimeZone("Asia/Makassar")

    /** The instant every fixture below is anchored to: 18:00 in WITA. */
    private val anchor = Instant.parse("2026-08-27T10:00:00Z").toEpochMilli()

    @Before
    fun setUp() {
        TimeZone.setDefault(wita)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalZone)
    }

    private fun after(amount: Long, unit: TimeUnit) = anchor + unit.toMillis(amount)

    // ---- the buckets ----

    @Test
    fun `under a minute is just now`() {
        assertEquals("Baru saja", formatNotificationTime(ISO_Z, anchor))
        assertEquals("Baru saja", formatNotificationTime(ISO_Z, after(59, TimeUnit.SECONDS)))
    }

    /**
     * A device clock behind the server's makes the row appear to have happened in the future.
     * Rather than "-3 mnt lalu", clock skew reads as just now.
     */
    @Test
    fun `a row from the future reads as just now, not as a negative age`() {
        assertEquals("Baru saja", formatNotificationTime(ISO_Z, anchor - TimeUnit.HOURS.toMillis(5)))
    }

    @Test
    fun `minutes are counted up to the hour`() {
        assertEquals("1 mnt lalu", formatNotificationTime(ISO_Z, after(1, TimeUnit.MINUTES)))
        assertEquals("59 mnt lalu", formatNotificationTime(ISO_Z, after(59, TimeUnit.MINUTES)))
    }

    @Test
    fun `hours are counted up to the day`() {
        assertEquals("1 jam lalu", formatNotificationTime(ISO_Z, after(60, TimeUnit.MINUTES)))
        assertEquals("23 jam lalu", formatNotificationTime(ISO_Z, after(23, TimeUnit.HOURS)))
    }

    /** `days.toInt() == 1`, so the whole of the second day is "Kemarin" — not just 24 hours in. */
    @Test
    fun `the second day is yesterday, right up to its end`() {
        assertEquals("Kemarin", formatNotificationTime(ISO_Z, after(24, TimeUnit.HOURS)))
        assertEquals("Kemarin", formatNotificationTime(ISO_Z, after(47, TimeUnit.HOURS)))
    }

    @Test
    fun `days are counted up to a week`() {
        assertEquals("2 hari lalu", formatNotificationTime(ISO_Z, after(48, TimeUnit.HOURS)))
        assertEquals("6 hari lalu", formatNotificationTime(ISO_Z, after(6, TimeUnit.DAYS)))
    }

    /** Past a week "8 hari lalu" stops being useful, so the row shows the date instead. */
    @Test
    fun `a week and older falls back to the date, in Indonesian`() {
        assertEquals("27 Agu 2026", formatNotificationTime(ISO_Z, after(7, TimeUnit.DAYS)))
        assertEquals("27 Agu 2026", formatNotificationTime(ISO_Z, after(400, TimeUnit.DAYS)))
    }

    // ---- the five accepted patterns ----

    @Test
    fun `a Z-terminated instant with milliseconds is read as UTC`() {
        assertEquals(
            "1 jam lalu",
            formatNotificationTime("2026-08-27T10:00:00.000Z", after(1, TimeUnit.HOURS)),
        )
    }

    @Test
    fun `a Z-terminated instant without milliseconds is read as UTC too`() {
        assertEquals(
            "1 jam lalu",
            formatNotificationTime("2026-08-27T10:00:00Z", after(1, TimeUnit.HOURS)),
        )
    }

    @Test
    fun `an explicit offset with milliseconds names the same instant`() {
        // 18:00+08:00 is 10:00Z — the same moment, written the other way.
        assertEquals(
            "1 jam lalu",
            formatNotificationTime("2026-08-27T18:00:00.000+08:00", after(1, TimeUnit.HOURS)),
        )
    }

    @Test
    fun `an explicit offset without milliseconds names the same instant`() {
        assertEquals(
            "1 jam lalu",
            formatNotificationTime("2026-08-27T18:00:00+08:00", after(1, TimeUnit.HOURS)),
        )
    }

    /**
     * The one pattern with no zone of its own. It is read in the JVM's default zone, so the same
     * string means a different instant on a phone in Jakarta than on one in Makassar — pinned here
     * against a fixed default rather than left to the box the tests run on.
     */
    @Test
    fun `a zoneless stamp is read in whatever zone the device is set to`() {
        val now = after(2, TimeUnit.HOURS) // 12:00Z
        // 18:00 WITA is 10:00Z, two hours before `now`.
        assertEquals("2 jam lalu", formatNotificationTime("2026-08-27T18:00:00", now))

        // The very same string, one hour younger, because 18:00 WIB is 11:00Z.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta")) // UTC+7
        assertEquals("1 jam lalu", formatNotificationTime("2026-08-27T18:00:00", now))
    }

    // ---- what is not a date ----

    /** A row is worth showing without its timestamp, so an unreadable one renders as nothing. */
    @Test
    fun `an unparseable value costs the stamp, not the row`() {
        assertEquals("", formatNotificationTime("kemarin sore", anchor))
        assertEquals("", formatNotificationTime("2026-08-27 10:00:00", anchor))
    }

    @Test
    fun `a blank value is not even attempted`() {
        assertEquals("", formatNotificationTime("", anchor))
        assertEquals("", formatNotificationTime("   ", anchor))
    }

    /** `now` defaults to the wall clock, which is what every real caller uses. */
    @Test
    fun `the default now is the wall clock`() {
        val iso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date(System.currentTimeMillis()))

        assertEquals("Baru saja", formatNotificationTime(iso))
    }

    private companion object {
        const val ISO_Z = "2026-08-27T10:00:00.000Z"
    }
}
