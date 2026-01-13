package com.android.coreapp.utils

import java.text.SimpleDateFormat
import java.util.Locale

object UserUtils {

    private val monthNames = mapOf(
        1 to "Januari",
        2 to "Februari",
        3 to "Maret",
        4 to "April",
        5 to "Mei",
        6 to "Juni",
        7 to "Juli",
        8 to "Agustus",
        9 to "September",
        10 to "Oktober",
        11 to "November",
        12 to "Desember"
    )

    fun formatToIndonesianDate(dateString: String?): String {
        if (dateString.isNullOrEmpty()) return "-"

        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val date = inputFormat.parse(dateString) ?: return dateString

            val calendar = java.util.Calendar.getInstance()
            calendar.time = date

            val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)
            val month = monthNames[calendar.get(java.util.Calendar.MONTH) + 1] ?: ""
            val year = calendar.get(java.util.Calendar.YEAR)

            "$day $month $year"
        } catch (e: Exception) {
            dateString
        }
    }

    fun religionTypeMapper(religion: String?): String {
        return when (religion){
            "ISLAM" -> "Islam"
            "CHRISTIAN" -> "Kristen"
            "CATHOLIC" -> "Katolik"
            "HINDU" -> "Hindu"
            "BUDDHIST" -> "Budha"
            "CONFUCIAN" -> "Konghucu"
            else -> "Lainnya"
        }
    }

    fun genderTypeMapper(gender: String?): String{
        return when (gender){
            "MALE" -> "Laki-laki"
            "FEMALE" -> "Perempuan"
            else -> "Lainnya"
        }
    }

    fun transportationTypeMapper(transportation: String?): String{
        return when (transportation){
            "MOTORCYCLE" -> "Motor"
            "CAR" -> "Mobil"
            else -> "Lainnya"
        }
    }
}