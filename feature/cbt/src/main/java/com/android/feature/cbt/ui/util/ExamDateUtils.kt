package com.android.feature.cbt.ui.util

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object ExamDateUtils {

    private val idLocale = Locale("id", "ID")
    private val windowFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", idLocale)
    private val dayFormatter = DateTimeFormatter.ofPattern("EEE", idLocale)
    private val monthFormatter = DateTimeFormatter.ofPattern("MMM", idLocale)
    private val proofFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy, HH:mm", idLocale)
    private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm", idLocale)

    fun windowDateTime(dateTime: LocalDateTime): String = dateTime.format(windowFormatter)

    fun proofDateTime(dateTime: LocalDateTime): String = dateTime.format(proofFormatter)

    fun dayName(dateTime: LocalDateTime): String = dateTime.format(dayFormatter).trimEnd('.')

    fun monthName(dateTime: LocalDateTime): String = dateTime.format(monthFormatter).trimEnd('.')

    fun clock(dateTime: LocalDateTime): String = dateTime.format(clockFormatter)

    fun window(openAt: LocalDateTime?, dueAt: LocalDateTime?): String? {
        if (openAt == null && dueAt == null) return null
        if (openAt == null) return "Sampai ${windowDateTime(dueAt!!)}"
        if (dueAt == null) return "Mulai ${clock(openAt)}"
        val sameDay = openAt.toLocalDate() == dueAt.toLocalDate()
        val end = if (sameDay) clock(dueAt) else "${dueAt.dayOfMonth} ${monthName(dueAt)}, ${clock(dueAt)}"
        return "${clock(openAt)} – $end"
    }

    fun timeUntil(now: LocalDateTime, target: LocalDateTime): String? {
        val minutes = java.time.Duration.between(now, target).toMinutes()
        if (minutes < 0 || minutes >= 24 * 60) return null
        if (minutes < 1) return "kurang dari semenit"
        val hours = minutes / 60
        val restMinutes = minutes % 60
        return when {
            hours == 0L -> "$minutes menit"
            restMinutes == 0L -> "$hours jam"
            else -> "$hours jam $restMinutes menit"
        }
    }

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
