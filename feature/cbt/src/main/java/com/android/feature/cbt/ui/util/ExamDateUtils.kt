package com.android.feature.cbt.ui.util

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything date/time-shaped the CBT UI needs, in Indonesian locale. */
internal object ExamDateUtils {

    private val idLocale = Locale("id", "ID")
    private val windowFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", idLocale)
    private val dayFormatter = DateTimeFormatter.ofPattern("EEE", idLocale)
    private val monthFormatter = DateTimeFormatter.ofPattern("MMM", idLocale)
    private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm", idLocale)

    /** e.g. "21 Jul 2026, 08:00". */
    fun windowDateTime(dateTime: LocalDateTime): String = dateTime.format(windowFormatter)

    /** e.g. "Sen". Some ICU versions append a period to the short day/month; the list's date column
     *  stacks these under a numeral, where a stray dot just reads as dirt. */
    fun dayName(dateTime: LocalDateTime): String = dateTime.format(dayFormatter).trimEnd('.')

    /** e.g. "Agu". */
    fun monthName(dateTime: LocalDateTime): String = dateTime.format(monthFormatter).trimEnd('.')

    /** e.g. "08:00". */
    fun clock(dateTime: LocalDateTime): String = dateTime.format(clockFormatter)

    /**
     * The exam's window as one line: "08:00 – 10:00" when it opens and closes the same day, or
     * "08:00 – 22 Jul, 10:00" when it spans days. Null when the exam isn't scheduled at all.
     */
    fun window(openAt: LocalDateTime?, dueAt: LocalDateTime?): String? {
        if (openAt == null && dueAt == null) return null
        if (openAt == null) return "Sampai ${windowDateTime(dueAt!!)}"
        if (dueAt == null) return "Mulai ${clock(openAt)}"
        val sameDay = openAt.toLocalDate() == dueAt.toLocalDate()
        val end = if (sameDay) clock(dueAt) else "${dueAt.dayOfMonth} ${monthName(dueAt)}, ${clock(dueAt)}"
        return "${clock(openAt)} – $end"
    }

    /**
     * How long until [target], as "45 menit" / "2 jam 10 menit" / "3 jam". Null once [target] has
     * passed or is more than a day out — past that the date itself is the useful answer, and a
     * "2 hari lagi" line on every card is noise the student has to read past.
     */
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
