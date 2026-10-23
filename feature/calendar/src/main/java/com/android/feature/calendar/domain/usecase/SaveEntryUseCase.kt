package com.android.feature.calendar.domain.usecase

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.EntryDraft
import com.android.feature.calendar.domain.model.WriteOutcome
import com.android.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow

class SaveEntryUseCase(private val repository: CalendarRepository) {
    operator fun invoke(original: CalendarEntry?, draft: EntryDraft, confirm: Boolean): Flow<Resource<WriteOutcome>> =
        if (original == null) {
            repository.createEntry(draft, confirm)
        } else {
            repository.updateEntry(original.id, draft.changesFrom(original), confirm)
        }
}
