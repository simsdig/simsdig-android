package com.android.feature.attendance.util

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object DateUtils {

    fun parseIsoToMillis(isoDate: String?): Long {
        if (isoDate.isNullOrBlank()) return System.currentTimeMillis()
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            format.timeZone = TimeZone.getTimeZone("UTC")
            format.parse(isoDate)?.time ?: System.currentTimeMillis()
        } catch (e: Exception) {
            try {
                val simpleFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                simpleFormat.parse(isoDate)?.time ?: System.currentTimeMillis()
            } catch (e2: Exception) {
                System.currentTimeMillis()
            }
        }
    }

    fun formatDate(millis: Long): String {
        val format = SimpleDateFormat("d MMM yyyy", Locale("id", "ID"))
        return format.format(millis)
    }

    /**
     * The calendar day of a server date: `"2026-07-31T00:00:00.000Z"` → `"2026-07-31"`.
     *
     * A record's `date` is a Prisma `DateTime @db.Date`, and the API hands the row straight to
     * `NextResponse.json` — so what reads in the contract like a plain day arrives as a full UTC
     * timestamp pinned to midnight. Cutting the time part off loses nothing (that midnight *is* the
     * day) and turns the value into something that can be compared to a `LocalDate.toString()`,
     * which is what the whole app assumes it already is. A value that really did come back as
     * `yyyy-MM-dd` passes through untouched, as does anything shaped unexpectedly.
     */
    fun toCalendarDate(date: String): String =
        if (date.length > 10 && date[10] == 'T') date.take(10) else date
}
