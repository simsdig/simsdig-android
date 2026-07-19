package com.android.feature.calendar.domain.repository

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.CalendarEntry
import java.time.LocalDate

interface CalendarRepository {

    /**
     * School-calendar entries whose date falls within [startDate]..[endDate] (inclusive).
     * Results are cached per range for a short window; [forceRefresh] bypasses the cache.
     */
    suspend fun getEntries(
        startDate: LocalDate,
        endDate: LocalDate,
        forceRefresh: Boolean = false,
    ): Resource<List<CalendarEntry>>
}
