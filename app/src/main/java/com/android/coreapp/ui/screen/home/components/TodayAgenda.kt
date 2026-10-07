package com.android.coreapp.ui.screen.home.components

import com.android.core.common.user.model.UserType
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.jadwal.domain.model.ScheduleEntry
import java.time.LocalDate

/*
 * What the "Agenda hari ini" row says, kept free of Compose so it can be tested. The rules follow
 * iOS `HomeScheduleModel` and KB SG-A-17 rules 11 and 12: on a holiday a student has no lessons, and
 * a Kegiatan is information that is listed whatever else the day holds.
 */

/** One of the agenda's two reads, as Beranda last saw it. */
internal data class AgendaRead<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = false,
    val failed: Boolean = false
) {
    companion object {
        /** A read that does not apply, e.g. lessons for an account that has none of its own. */
        fun <T> none(): AgendaRead<T> = AgendaRead()
    }
}

/** What the row shows under its title. */
sealed interface AgendaDetail {
    /** Nothing to list yet and a read still running: the shimmer. */
    data object Loading : AgendaDetail

    /** A read failed and there is nothing to list. */
    data object Failed : AgendaDetail

    /** Both reads answered and today holds nothing. */
    data object Empty : AgendaDetail

    /** One line per kind of item, the day's first (holiday or lesson) before its Kegiatan. */
    data class Lines(val lines: List<String>) : AgendaDetail
}

internal const val AGENDA_EMPTY = "Tidak ada agenda"
internal const val AGENDA_FAILED = "Gagal memuat agenda"

/**
 * Whose lessons Beranda lists: a student's class or a teacher's own periods. Any other account
 * reads the whole school's timetable from `JadwalRepository` (it has none of its own), which is not
 * this reader's agenda, so Beranda leaves lessons out for them.
 */
internal fun hasOwnLessons(userType: UserType): Boolean =
    userType == UserType.STUDENT || userType == UserType.TEACHER

/**
 * Today's agenda from its parts.
 *
 *  - [holiday] counts only when it is dated [today]. It then replaces the lessons — the holiday
 *    first, then today's Kegiatan — even when the lessons read failed or is still running.
 *  - Otherwise the lessons, then the Kegiatan after them: a Kegiatan carries no time, so it cannot
 *    be placed between timed lessons. The lesson line names the period on now, else the next one,
 *    else the last (see [agendaLine]).
 *  - The failure line shows only when a read failed and there is nothing to list; a read still
 *    running with nothing to list shows the shimmer instead.
 */
internal fun todayAgenda(
    lessons: AgendaRead<ScheduleEntry>,
    events: AgendaRead<CalendarEntry>,
    holiday: AttendanceHoliday?,
    today: LocalDate,
    nowMinutes: Int
): AgendaDetail {
    val holidayToday = holiday?.takeIf { it.date.trim() == today.toString() }
    val first = if (holidayToday != null) {
        holidayLine(holidayToday)
    } else {
        agendaLine(lessons.items, nowMinutes)
    }
    val lines = listOfNotNull(first, eventsLine(events.items))
    // A holiday dated today always names a line, so from here on there is no holiday today.
    if (lines.isNotEmpty()) return AgendaDetail.Lines(lines)

    return when {
        lessons.isLoading || events.isLoading -> AgendaDetail.Loading
        lessons.failed || events.failed -> AgendaDetail.Failed
        else -> AgendaDetail.Empty
    }
}

/** "Libur nasional · Hari Kemerdekaan RI". */
private fun holidayLine(holiday: AttendanceHoliday): String =
    listOfNotNull(holiday.kind.label, holiday.title.trim().ifBlank { null }).joinToString(" · ")

/** "Kegiatan · Class Meeting, Pentas Seni", or null on a day without one. */
private fun eventsLine(events: List<CalendarEntry>): String? {
    val titles = events.mapNotNull { it.title.trim().ifBlank { null } }
    if (titles.isEmpty()) return null
    return "Kegiatan · ${titles.joinToString(", ")}"
}
