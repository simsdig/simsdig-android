package com.android.feature.roombooking.ui.components

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object BookingFormat {
    private val locale = Locale("id", "ID")
    private val dateFmt = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", locale)
    private val compactDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", locale)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", locale)

    fun date(dt: LocalDateTime): String = dt.format(dateFmt)

    fun friendlyDate(isoDate: String): String =
        if (isoDate.isBlank()) {
            ""
        } else {
            try {
                LocalDate.parse(isoDate).format(dateFmt)
            } catch (_: Exception) {
                isoDate
            }
        }

    fun friendlyDateCompact(isoDate: String): String =
        if (isoDate.isBlank()) {
            ""
        } else {
            try {
                LocalDate.parse(isoDate).format(compactDateFmt)
            } catch (_: Exception) {
                isoDate
            }
        }

    fun time(dt: LocalDateTime): String = dt.format(timeFmt)

    fun timeRange(start: LocalDateTime, end: LocalDateTime): String =
        if (start.toLocalDate() == end.toLocalDate()) {
            "${time(start)} – ${time(end)}"
        } else {
            "${date(start)} ${time(start)} – ${date(end)} ${time(end)}"
        }
}
