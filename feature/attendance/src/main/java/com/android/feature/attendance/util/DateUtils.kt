package com.android.feature.attendance.util

object DateUtils {

    fun toCalendarDate(date: String): String =
        // Take the date part as is: parsing through a timezone shifts a calendar day by one.
        if (date.length > 10 && date[10] == 'T') date.take(10) else date
}
