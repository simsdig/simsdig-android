package com.android.coreapp.ui.screen.notification

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private val ISO_PATTERNS = listOf(
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    "yyyy-MM-dd'T'HH:mm:ss'Z'",
    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    "yyyy-MM-dd'T'HH:mm:ssXXX",
    "yyyy-MM-dd'T'HH:mm:ss",
)

/**
 * Turns the row's ISO instant into how long ago it happened, which is the only thing a bell row is
 * ever asked. Falls back to an absolute date past a week, where "8 hari lalu" stops being useful,
 * and to an empty string on an unparseable value — a row is worth showing without its timestamp.
 */
fun formatNotificationTime(iso: String, now: Long = System.currentTimeMillis()): String {
    val date = parseIso(iso) ?: return ""
    val elapsed = now - date.time
    if (elapsed < 0) return "Baru saja"

    val minutes = TimeUnit.MILLISECONDS.toMinutes(elapsed)
    val hours = TimeUnit.MILLISECONDS.toHours(elapsed)
    val days = TimeUnit.MILLISECONDS.toDays(elapsed)

    return when {
        minutes < 1 -> "Baru saja"
        minutes < 60 -> "$minutes mnt lalu"
        hours < 24 -> "$hours jam lalu"
        days.toInt() == 1 -> "Kemarin"
        days < 7 -> "$days hari lalu"
        else -> SimpleDateFormat("d MMM yyyy", Locale("id", "ID")).format(date)
    }
}

private fun parseIso(iso: String): Date? {
    if (iso.isBlank()) return null
    for (pattern in ISO_PATTERNS) {
        runCatching {
            val parser = SimpleDateFormat(pattern, Locale.US)
            if (pattern.endsWith("'Z'")) parser.timeZone = TimeZone.getTimeZone("UTC")
            parser.parse(iso)
        }.getOrNull()?.let { return it }
    }
    return null
}
