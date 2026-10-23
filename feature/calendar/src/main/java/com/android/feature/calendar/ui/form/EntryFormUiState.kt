package com.android.feature.calendar.ui.form

import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryDraft
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.ui.calendar.CalendarMessage
import java.time.LocalDate

data class EntryFormUiState(
    val entryId: String?,
    val original: CalendarEntry? = null,
    val isLoadingEntry: Boolean = false,
    val loadError: String? = null,
    val kind: EntryKind = EntryKind.HOLIDAY,
    val title: String = "",
    val startDate: LocalDate,
    val endDate: LocalDate = startDate,
    val allGroups: Boolean = true,
    val groupIds: Set<String> = emptySet(),
    val groups: List<TargetGroup> = emptyList(),
    val isLoadingGroups: Boolean = false,
    val groupsError: String? = null,
    val showTitleError: Boolean = false,
    val showTargetError: Boolean = false,
    val isSaving: Boolean = false,
    val confirmation: PendingSave? = null,
) {
    val isEdit: Boolean get() = entryId != null

    val showTarget: Boolean get() = kind == EntryKind.HOLIDAY

    val isReady: Boolean get() = !isLoadingEntry && loadError == null

    /**
     * Not while a save is out or awaiting confirmation: what is saved must be what was previewed and
     * confirmed.
     */
    val isEditable: Boolean get() = isReady && !isSaving && confirmation == null

    val isLockedToTitle: Boolean
        get() = original?.let { it.kind == EntryKind.HOLIDAY && it.hasStarted } == true

    val isDetailEditable: Boolean get() = isEditable && !isLockedToTitle

    /**
     * On a started Libur everything but the title comes from the stored entry, so its PATCH only
     * carries the title.
     */
    val draft: EntryDraft
        get() {
            val locked = original?.takeIf { isLockedToTitle }
            return EntryDraft(
                kind = locked?.kind ?: kind,
                title = title,
                startDate = locked?.startDate ?: startDate,
                endDate = locked?.endDate ?: endDate,
                allGroups = if (locked != null) locked.target?.allGroups ?: true else allGroups,
                groupIds = if (locked != null) locked.target?.groups?.map { it.id }?.toSet().orEmpty() else groupIds,
            )
        }
}

data class PendingSave(val impact: CalendarImpact, val draft: EntryDraft)

sealed interface EntryFormEffect {
    data class Saved(val startDate: LocalDate, val endDate: LocalDate) : EntryFormEffect

    data object Close : EntryFormEffect

    data class ShowMessage(val message: CalendarMessage) : EntryFormEffect
}
