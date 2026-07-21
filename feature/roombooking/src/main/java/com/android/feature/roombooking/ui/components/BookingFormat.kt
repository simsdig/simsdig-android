package com.android.feature.roombooking.ui.components

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Indonesian date/time formatting for booking cards and the detail sheet. */
internal object BookingFormat {
    private val locale = Locale("id", "ID")
    private val dateFmt = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", locale)
    private val compactDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", locale)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", locale)

    fun date(dt: LocalDateTime): String = dt.format(dateFmt)

    /** "2026-07-25" -> "Sab, 25 Jul 2026"; returns the input unchanged if it can't be parsed. */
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

    /** "2026-07-25" -> "25 Jul 2026" (no weekday) — compact enough for a two-column date field. */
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

    /** "08:00 – 10:00" (same day) or "21 Jul 08:00 – 22 Jul 06:00" (spans days). */
    fun timeRange(start: LocalDateTime, end: LocalDateTime): String =
        if (start.toLocalDate() == end.toLocalDate()) {
            "${time(start)} – ${time(end)}"
        } else {
            "${date(start)} ${time(start)} – ${date(end)} ${time(end)}"
        }
}
