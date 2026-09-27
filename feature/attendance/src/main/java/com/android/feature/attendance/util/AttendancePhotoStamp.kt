package com.android.feature.attendance.util

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The line stamped into the bottom corner of a punch photo (KB SG-A-12 rule 35), in exactly the
 * shape the rule gives: `15/09/2026 07.12 · -0.4948, 117.1436`.
 *
 * The time is the school's, read off the server-corrected clock the screen already runs on, so the
 * stamp agrees with the time the server records for the punch rather than with a phone set to
 * another zone. Four decimals of a degree is about 11 metres — the precision the rule shows, and
 * finer than the GPS fix behind it.
 */
object AttendancePhotoStamp {

    private val DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH.mm", Locale.ROOT)

    fun text(at: ZonedDateTime, latitude: Double?, longitude: Double?): String {
        val whenText = at.format(DATE_TIME)
        if (latitude == null || longitude == null) return whenText
        return "$whenText · ${coordinate(latitude)}, ${coordinate(longitude)}"
    }

    /** Always a dot for the decimal point, whatever the phone's locale would print. */
    private fun coordinate(value: Double): String = String.format(Locale.ROOT, "%.4f", value)
}
