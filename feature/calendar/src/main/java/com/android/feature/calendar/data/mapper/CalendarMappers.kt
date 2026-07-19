package com.android.feature.calendar.data.mapper

import com.android.feature.calendar.data.remote.dto.SchoolCalendarEntryDto
import com.android.feature.calendar.data.remote.dto.SchoolCalendarListResponse
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.SchoolCalendarType
import java.time.LocalDate

object CalendarMappers {

    fun toDomainList(response: SchoolCalendarListResponse): List<CalendarEntry> =
        response.result.orEmpty()
            .mapNotNull { it.toDomainOrNull() }
            .sortedBy { it.date }

    /** Drops rows without a parseable date or id — everything downstream can assume both exist. */
    private fun SchoolCalendarEntryDto.toDomainOrNull(): CalendarEntry? {
        val parsedDate = parseDate(date) ?: return null
        val entryId = id ?: return null
        return CalendarEntry(
            id = entryId,
            date = parsedDate,
            type = SchoolCalendarType.fromApiKey(type),
            title = title?.takeIf { it.isNotBlank() } ?: "(Tanpa judul)",
            description = description?.takeIf { it.isNotBlank() },
            appliesToRoles = appliesToRoles.orEmpty().filterNotNull().filter { it.isNotBlank() },
        )
    }

    /**
     * Accepts a plain ISO date (`2026-07-21`) or an ISO datetime (`2026-07-21T00:00:00.000Z`) by
     * taking the leading date part; returns null on anything unparseable.
     */
    private fun parseDate(raw: String?): LocalDate? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length < 10) return null
        return try {
            LocalDate.parse(trimmed.substring(0, 10))
        } catch (_: Exception) {
            null
        }
    }
}
