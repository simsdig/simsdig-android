package com.android.feature.calendar.domain.repository

import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryChanges
import com.android.feature.calendar.domain.model.EntryDraft
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.domain.model.WriteOutcome
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface CalendarRepository {

    /**
     * Every entry with a date inside [from]..[to]. Cached per range for a short window and dropped
     * on any write; [forceRefresh] bypasses the cache.
     */
    fun getEntries(from: LocalDate, to: LocalDate, forceRefresh: Boolean = false): Flow<Resource<List<CalendarEntry>>>

    fun getEntry(entryId: String): Flow<Resource<CalendarEntry>>

    fun getTargetGroups(): Flow<Resource<List<TargetGroup>>>

    fun previewImpact(action: ImpactAction): Flow<Resource<CalendarImpact>>

    fun createEntry(draft: EntryDraft, confirm: Boolean): Flow<Resource<WriteOutcome>>

    fun updateEntry(entryId: String, changes: EntryChanges, confirm: Boolean): Flow<Resource<WriteOutcome>>

    fun deleteEntry(entryId: String, confirm: Boolean): Flow<Resource<WriteOutcome>>
}
