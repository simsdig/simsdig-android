package com.android.feature.achievement.domain.model

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

object AchievementDateWindow {

    const val YEARS_BACK: Long = 3

    const val PATTERN: String = "yyyy-MM-dd"

    fun earliest(today: LocalDate): LocalDate = today.minusYears(YEARS_BACK)

    fun contains(date: LocalDate, today: LocalDate): Boolean =
        !date.isBefore(earliest(today)) && !date.isAfter(today)

    fun parse(value: String?): LocalDate? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        return try {
            LocalDate.parse(text)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun outOfWindowMessage(): String = "Tanggal maksimal $YEARS_BACK tahun lalu dan tidak boleh di masa depan"

    fun utcMillisRange(today: LocalDate): LongRange =
        earliest(today).toUtcMillis()..today.toUtcMillis()

    fun yearRange(today: LocalDate): IntRange = earliest(today).year..today.year

    private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
