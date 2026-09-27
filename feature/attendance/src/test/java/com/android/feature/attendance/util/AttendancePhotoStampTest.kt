package com.android.feature.attendance.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** The line stamped into a punch photo, in exactly the shape KB SG-A-12 rule 35 gives. */
class AttendancePhotoStampTest {

    private val at = ZonedDateTime.of(2026, 9, 15, 7, 12, 40, 0, ZoneId.of("Asia/Makassar"))

    @Test
    fun `the stamp reads date, time and coordinates as the rule shows them`() {
        assertEquals(
            "15/09/2026 07.12 · -0.4948, 117.1436",
            AttendancePhotoStamp.text(at, latitude = -0.49483, longitude = 117.14361)
        )
    }

    @Test
    fun `the decimal point stays a dot whatever the phone's language`() {
        val previous = Locale.getDefault()
        try {
            // Indonesian writes a decimal comma; the stamp must not.
            Locale.setDefault(Locale.forLanguageTag("id-ID"))
            assertEquals(
                "15/09/2026 07.12 · -0.4948, 117.1436",
                AttendancePhotoStamp.text(at, latitude = -0.4948, longitude = 117.1436)
            )
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `with no fix the stamp carries the time alone`() {
        assertEquals("15/09/2026 07.12", AttendancePhotoStamp.text(at, latitude = null, longitude = 117.1))
    }
}
