package com.android.feature.lms.ui.components

private val IndonesianShortMonths =
    listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

/** Formats an ISO date/timestamp to a readable "d MMM yyyy" (e.g. "16 Jul 2026"); falls back to raw. */
internal fun formatDate(raw: String): String {
    val parts = raw.substringBefore('T').split('-')
    if (parts.size != 3) return raw
    val month = parts[1].toIntOrNull()
    val day = parts[2].toIntOrNull()
    if (month == null || day == null || month !in 1..12) return raw
    return "$day ${IndonesianShortMonths[month - 1]} ${parts[0]}"
}

/**
 * Formats an ISO timestamp to "d MMM yyyy HH.mm" in the device's own time zone (e.g.
 * "16 Jul 2026 14.30"). Quiz deadlines and submission times are the one place in LMS where the
 * clock time matters as much as the date — a quiz can close at 14.30 the same day it opened.
 * Falls back to [formatDate] for a date-only value, and to the raw string when unparseable.
 */
internal fun formatDateTime(raw: String): String {
    val instant = try {
        java.time.OffsetDateTime.parse(raw).atZoneSameInstant(java.time.ZoneId.systemDefault())
    } catch (_: Exception) {
        return formatDate(raw)
    }
    return "${formatDate(instant.toLocalDate().toString())} " +
        "%02d.%02d".format(instant.hour, instant.minute)
}

/** Renders a grade without a trailing ".0" for whole numbers. Used by the assignment detail. */
internal fun formatGrade(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
