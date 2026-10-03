package com.android.feature.calendar.domain.usecase

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow

/** One entry, read fresh, so the edit form starts from what is stored and its `hasStarted`. */
class GetEntryUseCase(private val repository: CalendarRepository) {
    operator fun invoke(entryId: String): Flow<Resource<CalendarEntry>> = repository.getEntry(entryId)
}
