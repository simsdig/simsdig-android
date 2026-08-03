package com.android.feature.jadwal.ui.util

/**
 * Maps the backend's integer `dayOfWeek` to an Indonesian day label.
 *
 * Core stores it JS-style, 0=Minggu..6=Sabtu: the schedule schema validates `0..6` and the calendar
 * service matches occurrences with `date.getDay() === schedule.dayOfWeek`. The ISO-8601 reading
 * (1=Senin..7=Minggu) is still tolerated here, because callers on the Android side hand over
 * `java.time` day numbers, which use it. Day tabs are derived from the values actually present in
 * the data (see [orderIndex]), so the two conventions only ever meet through this object.
 */
object DayOfWeekLabels {

    fun label(day: Int): String = when (day) {
        0 -> "Minggu"
        1 -> "Senin"
        2 -> "Selasa"
        3 -> "Rabu"
        4 -> "Kamis"
        5 -> "Jumat"
        6 -> "Sabtu"
        7 -> "Minggu"
        else -> "Hari $day"
    }

    /**
     * Sort key that renders the school week Senin-first, with Minggu (0 or 7) last.
     * Used to order day tabs.
     */
    fun orderIndex(day: Int): Int = when (day) {
        0, 7 -> 7 // Minggu at the end
        else -> day // Senin(1)..Sabtu(6)
    }
}
