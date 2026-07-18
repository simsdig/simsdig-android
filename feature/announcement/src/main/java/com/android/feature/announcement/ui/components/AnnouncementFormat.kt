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

/**
 * Formats an ISO-8601 timestamp (e.g. "2019-08-24T14:15:22.123Z", UTC) into a
 * human-readable Indonesian date. Falls back to the raw string if parsing fails.
 */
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
            // try the next pattern
        }
    }
    return iso
}

/** Strips HTML tags and common entities so an excerpt renders as plain text. */
fun stripHtml(html: String): String =
    html.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim()

/**
 * Estimates reading time from HTML body content at ~200 words per minute and
 * returns a localized label like "3 mnt baca". Always at least "1 mnt baca".
 */
fun estimateReadingTime(html: String, wordsPerMinute: Int = 200): String {
    val words = stripHtml(html).split(Regex("\\s+")).count { it.isNotBlank() }
    val minutes = (words + wordsPerMinute - 1) / wordsPerMinute // ceil
    return "${minutes.coerceAtLeast(1)} mnt baca"
}
