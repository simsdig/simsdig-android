package com.android.feature.jadwal.ui.util

/**
 * Maps the backend's integer `dayOfWeek` to an Indonesian day label.
 *
 * The exact convention (0=Minggu..6=Sabtu as in JS `getDay`, vs 1=Senin..7=Minggu ISO-8601)
 * is NOT yet confirmed against real data — both are handled here, and this is the single place
 * to correct once verified. Day tabs are derived from the values actually present in the data
 * (see [orderIndex]) so the UI stays correct regardless of which convention the backend uses.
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
