package com.android.feature.calendar.domain.usecase

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.YearMonth

/**
 * Emits the school-calendar entries for a whole [month] (first day..last day), preceded by a
 * [Resource.Loading] tick so the screen can show its loading state.
 */
class GetCalendarEntriesUseCase(
    private val repository: CalendarRepository,
) {
    operator fun invoke(
        month: YearMonth,
        forceRefresh: Boolean = false,
    ): Flow<Resource<List<CalendarEntry>>> = flow {
        emit(Resource.Loading())
        emit(
            repository.getEntries(
                startDate = month.atDay(1),
                endDate = month.atEndOfMonth(),
                forceRefresh = forceRefresh,
            )
        )
    }
}
