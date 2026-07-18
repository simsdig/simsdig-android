package com.android.coreapp.ui.screen.home.components

import java.util.Calendar

/** Time-of-day Indonesian greeting used by the beranda header. */
fun greetings(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 0..11 -> "Selamat Pagi"
        in 12..17 -> "Selamat Siang"
        else -> "Selamat Malam"
    }
}
