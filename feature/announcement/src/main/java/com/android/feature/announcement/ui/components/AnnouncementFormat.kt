package com.android.feature.announcement.ui.components

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private val ISO_PATTERNS = listOf(
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    "yyyy-MM-dd'T'HH:mm:ss'Z'",
    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    "yyyy-MM-dd'T'HH:mm:ssXXX",
    "yyyy-MM-dd'T'HH:mm:ss"
)

fun formatIsoDate(iso: String, pattern: String = "d MMM yyyy"): String {
    if (iso.isBlank()) return ""
    val output = SimpleDateFormat(pattern, Locale("id", "ID"))
    for (p in ISO_PATTERNS) {
        try {
            val parser = SimpleDateFormat(p, Locale.US)
            if (p.endsWith("'Z'")) parser.timeZone = TimeZone.getTimeZone("UTC")
            val date = parser.parse(iso) ?: continue
            return output.format(date)
        } catch (_: Exception) {
        }
    }
    return iso
}

fun stripHtml(html: String): String =
    html.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim()

fun estimateReadingTime(html: String, wordsPerMinute: Int = 200): String {
    val words = stripHtml(html).split(Regex("\\s+")).count { it.isNotBlank() }
    val minutes = (words + wordsPerMinute - 1) / wordsPerMinute
    return "${minutes.coerceAtLeast(1)} mnt baca"
}
