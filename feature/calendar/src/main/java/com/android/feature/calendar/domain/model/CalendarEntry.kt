package com.android.feature.calendar.domain.model

import java.time.LocalDate

/** The two kinds of entry KB SG-A-17 knows: a Libur (holiday) and a Kegiatan (activity). */
enum class EntryKind { HOLIDAY, EVENT }

/** An attendance group a Libur can target. */
data class TargetGroup(val id: String, val name: String)

/**
 * Whom a Libur reaches: every group that follows the school calendar ([allGroups], which also
 * covers groups created later), or the listed [groups].
 */
data class EntryTarget(val allGroups: Boolean, val groups: List<TargetGroup>)

/**
 * One Libur or Kegiatan over [startDate]..[endDate], both inclusive and equal for a single day.
 * Entries may share dates.
 */
data class CalendarEntry(
    val id: String,
    val kind: EntryKind,
    val title: String,
    val description: String?,
    val startDate: LocalDate,
    val endDate: LocalDate,
    /** Null on a Kegiatan, which has no target. */
    val target: EntryTarget?,
    /**
     * Whether the Libur has already started for anybody (rules 20 to 22). Its dates, target and
     * kind can then no longer change, and it can no longer be deleted. Always false on a Kegiatan.
     */
    val hasStarted: Boolean,
) {
    val isSingleDay: Boolean get() = startDate == endDate

    fun covers(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)
}
