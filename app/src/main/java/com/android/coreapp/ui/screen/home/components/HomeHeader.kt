package com.android.coreapp.ui.screen.home.components

import java.util.Calendar

/**
 * Time-of-day Indonesian greeting used by the beranda header, in sentence case as the design writes
 * it ("Selamat pagi,"). The header adds the comma.
 */
fun greetings(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String =
    when (hour) {
        in 0..11 -> "Selamat pagi"
        in 12..17 -> "Selamat siang"
        else -> "Selamat malam"
    }
