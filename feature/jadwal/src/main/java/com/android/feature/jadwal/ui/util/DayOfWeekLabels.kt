package com.android.feature.jadwal.ui.util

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

    fun orderIndex(day: Int): Int = when (day) {
        0, 7 -> 7
        else -> day
    }
}
