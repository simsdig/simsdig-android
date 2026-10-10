package com.android.feature.calendar.domain.usecase

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

/** Every entry touching [month], including a range that starts before it or ends after it. */
class GetMonthEntriesUseCase(private val repository: CalendarRepository) {
    operator fun invoke(month: YearMonth, forceRefresh: Boolean = false): Flow<Resource<List<CalendarEntry>>> =
        repository.getEntries(from = month.atDay(1), to = month.atEndOfMonth(), forceRefresh = forceRefresh)
}
