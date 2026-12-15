package com.android.feature.letter.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object LetterFormat {

    private val indonesia = Locale("id", "ID")
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", indonesia)
    private val stampFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH.mm", indonesia)
    private val timeFormat = DateTimeFormatter.ofPattern("HH.mm", indonesia)
    private val shortDayFormat = DateTimeFormatter.ofPattern("d MMM", indonesia)

    // A date-time keeps its first ten characters, so a date never slides a day with the phone's zone.
    fun day(iso: String?): String {
        val date = parseDay(iso) ?: return "-"
        return dayFormat.format(date)
    }

    /** The day the instant falls on in [zone]; a string without a time keeps its plain date. */
    fun zonedDay(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String {
        if (iso.isNullOrBlank()) return "-"
        val moment = runCatching { Instant.parse(iso).atZone(zone) }.getOrNull() ?: return day(iso)
        return dayFormat.format(moment)
    }

    fun parseDay(iso: String?): LocalDate? =
        iso?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.substring(0, 10)) }.getOrNull() }

    fun stamp(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String {
        if (iso.isNullOrBlank()) return "-"
        return runCatching { stampFormat.format(Instant.parse(iso).atZone(zone)) }.getOrDefault(day(iso))
    }

    /** "Hari ini 14.09", "Kemarin", "23 Nov", or the full day when the year differs. */
    fun relative(iso: String?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        if (iso.isNullOrBlank()) return "-"
        val moment = runCatching { Instant.parse(iso).atZone(zone) }.getOrNull() ?: return day(iso)
        val today = now.atZone(zone).toLocalDate()
        val date = moment.toLocalDate()
        return when {
            date == today -> "Hari ini ${timeFormat.format(moment)}"
            date == today.minusDays(1) -> "Kemarin"
            date.year == today.year -> shortDayFormat.format(date)
            else -> dayFormat.format(date)
        }
    }
}
