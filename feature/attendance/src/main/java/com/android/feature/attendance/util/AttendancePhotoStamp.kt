package com.android.feature.attendance.util

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object AttendancePhotoStamp {

    private val DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH.mm", Locale.ROOT)

    fun text(at: ZonedDateTime, latitude: Double?, longitude: Double?): String {
        val whenText = at.format(DATE_TIME)
        if (latitude == null || longitude == null) return whenText
        return "$whenText · ${coordinate(latitude)}, ${coordinate(longitude)}"
    }

    private fun coordinate(value: Double): String = String.format(Locale.ROOT, "%.4f", value)
}
