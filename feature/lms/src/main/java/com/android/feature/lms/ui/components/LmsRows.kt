package com.android.feature.lms.ui.components

private val IndonesianShortMonths =
    listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

internal fun formatDate(raw: String): String {
    val parts = raw.substringBefore('T').split('-')
    if (parts.size != 3) return raw
    val month = parts[1].toIntOrNull()
    val day = parts[2].toIntOrNull()
    if (month == null || day == null || month !in 1..12) return raw
    return "$day ${IndonesianShortMonths[month - 1]} ${parts[0]}"
}

internal fun formatDateTime(raw: String): String {
    val instant = try {
        java.time.OffsetDateTime.parse(raw).atZoneSameInstant(java.time.ZoneId.systemDefault())
    } catch (_: Exception) {
        return formatDate(raw)
    }
    return "${formatDate(instant.toLocalDate().toString())} " +
        "%02d.%02d".format(instant.hour, instant.minute)
}

internal fun formatGrade(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
