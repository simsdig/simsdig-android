package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.SlotWindow
import java.util.Locale

/** One period of the school day that owes a periodic tap. Minutes are minutes of the school day. */
data class PeriodicPeriod(
    /** Zero-based. */
    val index: Int,
    val count: Int,
    val startMinute: Int,
    /** Exclusive, except the last period, which runs on to the school end time and includes it. */
    val endMinute: Int
) {
    fun contains(minute: Int): Boolean =
        minute >= startMinute && (minute < endMinute || (index == count - 1 && minute == endMinute))
}

/**
 * The periodic tap a schedule asks for (KB SG-A-12 rules 17 and 90): one tap in every period of
 * [intervalMinutes] from the school start to the school end time.
 *
 * Cut the same way the server counts coverage (`computePeriodicCoverage` in Core): whole periods from
 * the start, the last one running on to the end rather than leaving a stub — 07:00 to 15:00 every 45
 * minutes is ten periods, the tenth 75 minutes long — and a span shorter than one interval is still
 * one period. Asking for a tap in a period the server would not count would be asking for nothing.
 */
data class PeriodicTapSchedule(
    val startMinute: Int,
    val endMinute: Int,
    val intervalMinutes: Int
) {
    val periodCount: Int
        get() = maxOf(1, (endMinute - startMinute) / intervalMinutes)

    /** The period [minute] falls in, or null outside the school hours. */
    fun periodAt(minute: Int): PeriodicPeriod? {
        if (minute < startMinute || minute > endMinute) return null
        val index = minOf((minute - startMinute) / intervalMinutes, periodCount - 1)
        return period(index)
    }

    /** The first period that starts after [minute], or null when none is left today. */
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
        /**
         * The schedule [window] asks for, or null when it asks for none — no interval, or no school
         * end time to run the periods to, which is also when the server refuses the tap.
         */
        fun from(window: SlotWindow?): PeriodicTapSchedule? {
            val interval = window?.periodicTapIntervalMinutes?.takeIf { it > 0 } ?: return null
            val start = window.startAt?.let(::parseMinutes) ?: return null
            val end = window.endAt?.let(::parseMinutes) ?: return null
            if (end <= start) return null
            return PeriodicTapSchedule(startMinute = start, endMinute = end, intervalMinutes = interval)
        }

        /** "HH:mm" as minutes of the day, or null when it isn't one. */
        fun parseMinutes(time: String): Int? {
            val parts = time.split(":")
            if (parts.size < 2) return null
            val hours = parts[0].toIntOrNull() ?: return null
            val minutes = parts[1].toIntOrNull() ?: return null
            if (hours !in 0..23 || minutes !in 0..59) return null
            return hours * 60 + minutes
        }

        /** Minutes of the day as "HH.mm", the way the rest of the screen writes a time. */
        fun formatMinutes(minute: Int): String =
            String.format(Locale.ROOT, "%02d.%02d", minute / 60, minute % 60)
    }
}
