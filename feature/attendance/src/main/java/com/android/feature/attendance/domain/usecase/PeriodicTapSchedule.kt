package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.SlotWindow
import java.util.Locale

data class PeriodicPeriod(
    val index: Int,
    val count: Int,
    val startMinute: Int,
    val endMinute: Int
) {
    fun contains(minute: Int): Boolean =
        minute >= startMinute && (minute < endMinute || (index == count - 1 && minute == endMinute))
}

// Periods are cut as the server counts coverage (computePeriodicCoverage): the last runs on to the end, no stub.
data class PeriodicTapSchedule(
    val startMinute: Int,
    val endMinute: Int,
    val intervalMinutes: Int
) {
    val periodCount: Int
        get() = maxOf(1, (endMinute - startMinute) / intervalMinutes)

    fun periodAt(minute: Int): PeriodicPeriod? {
        if (minute < startMinute || minute > endMinute) return null
        val index = minOf((minute - startMinute) / intervalMinutes, periodCount - 1)
        return period(index)
    }

    fun nextPeriodAfter(minute: Int): PeriodicPeriod? {
        if (minute < startMinute) return period(0)
        val current = periodAt(minute) ?: return null
        return if (current.index + 1 < periodCount) period(current.index + 1) else null
    }

    private fun period(index: Int): PeriodicPeriod {
        val start = startMinute + index * intervalMinutes
        val end = if (index == periodCount - 1) endMinute else start + intervalMinutes
        return PeriodicPeriod(index = index, count = periodCount, startMinute = start, endMinute = end)
    }

    companion object {
        fun from(window: SlotWindow?): PeriodicTapSchedule? {
            val interval = window?.periodicTapIntervalMinutes?.takeIf { it > 0 } ?: return null
            val start = window.startAt?.let(::parseMinutes) ?: return null
            val end = window.endAt?.let(::parseMinutes) ?: return null
            if (end <= start) return null
            return PeriodicTapSchedule(startMinute = start, endMinute = end, intervalMinutes = interval)
        }

        fun parseMinutes(time: String): Int? {
            val parts = time.split(":")
            if (parts.size < 2) return null
            val hours = parts[0].toIntOrNull() ?: return null
            val minutes = parts[1].toIntOrNull() ?: return null
            if (hours !in 0..23 || minutes !in 0..59) return null
            return hours * 60 + minutes
        }

        fun formatMinutes(minute: Int): String =
            String.format(Locale.ROOT, "%02d.%02d", minute / 60, minute % 60)
    }
}
