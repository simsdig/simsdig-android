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
}
