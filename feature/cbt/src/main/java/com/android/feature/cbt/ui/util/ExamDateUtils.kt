package com.android.feature.cbt.ui.util

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything date/time-shaped the CBT UI needs, in Indonesian locale. */
internal object ExamDateUtils {

    private val idLocale = Locale("id", "ID")
    private val windowFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", idLocale)

    /** e.g. "21 Jul 2026, 08:00". */
    fun windowDateTime(dateTime: LocalDateTime): String = dateTime.format(windowFormatter)

    /** e.g. "05:09" under an hour, "1:05:09" at or past one hour. Never negative — clamps at 0. */
    fun remainingTime(totalSeconds: Long): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val seconds = clamped % 60
        return if (hours > 0) {
            String.format(idLocale, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(idLocale, "%02d:%02d", minutes, seconds)
        }
    }
}
