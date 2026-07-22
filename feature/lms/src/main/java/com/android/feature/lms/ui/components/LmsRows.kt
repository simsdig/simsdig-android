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

/** Renders a grade without a trailing ".0" for whole numbers. Used by the assignment detail. */
internal fun formatGrade(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
