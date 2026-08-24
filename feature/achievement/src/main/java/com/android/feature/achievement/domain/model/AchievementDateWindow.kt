package com.android.feature.achievement.domain.model

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

/**
 * How far back an achievement may be dated: three years, up to today.
 *
 * Mirrors Core's `ACHIEVEMENT_DATE_WINDOW_YEARS` (CR-727), which narrowed the old 70-year window —
 * nobody files a competition result from decades back, so the wider bound only let a mistyped year
 * through. Kept here rather than inline in the picker so the bound the form offers and the bound the
 * form validates cannot drift apart.
 *
 * The window binds **the value being written**, not the record. A stored date that predates the rule
 * stays saveable as long as the edit does not touch it, which is why [contains] is only ever asked
 * about a date the user actually picked.
 */
object AchievementDateWindow {

    /** Same number as Core's shared constant; the copy below is derived from it, never hardcoded. */
    const val YEARS_BACK: Long = 3

    /** The form's own date format, and the one [parse] reads. */
    const val PATTERN: String = "yyyy-MM-dd"

    /** The oldest date that may be written, given what "today" is for the reader. */
    fun earliest(today: LocalDate): LocalDate = today.minusYears(YEARS_BACK)

    /** Whether [date] may be written at all. The upper bound is today: an achievement already happened. */
    fun contains(date: LocalDate, today: LocalDate): Boolean =
        !date.isBefore(earliest(today)) && !date.isAfter(today)

    /**
     * Reads a `yyyy-MM-dd` value, or null when it is blank or malformed. Malformed is treated as
     * "no date" rather than thrown: the value comes from a read-only picker, so a bad one means the
     * field was never filled.
     */
    fun parse(value: String?): LocalDate? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        return try {
            LocalDate.parse(text)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** The message shown when a picked date falls outside the window. */
    fun outOfWindowMessage(): String = "Tanggal maksimal $YEARS_BACK tahun lalu dan tidak boleh di masa depan"

    /**
     * The window as the Material date picker wants it: UTC midnight millis, inclusive both ends.
     *
     * UTC because the picker reports `selectedDateMillis` as UTC midnight of the tapped day, so
     * bounds built in any other zone would shift the edge days by one.
     */
    fun utcMillisRange(today: LocalDate): LongRange =
        earliest(today).toUtcMillis()..today.toUtcMillis()

    /** The years the picker's year grid may offer, matching [utcMillisRange]. */
    fun yearRange(today: LocalDate): IntRange = earliest(today).year..today.year

    private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
