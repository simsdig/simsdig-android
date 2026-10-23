package com.android.feature.calendar.domain.usecase

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.WriteOutcome
import com.android.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow

class DeleteEntryUseCase(private val repository: CalendarRepository) {
    operator fun invoke(entryId: String, confirm: Boolean): Flow<Resource<WriteOutcome>> =
        repository.deleteEntry(entryId, confirm)
}
