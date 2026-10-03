package com.android.feature.calendar.ui.form

import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryDraft
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.ui.calendar.CalendarMessage
import java.time.LocalDate

data class EntryFormUiState(
    /** The entry being edited; null on "Tambah ke kalender". */
    val entryId: String?,
    /** The entry as stored, once read. The PATCH sends only what differs from it. */
    val original: CalendarEntry? = null,
    val isLoadingEntry: Boolean = false,
    val loadError: String? = null,
    val kind: EntryKind = EntryKind.HOLIDAY,
    val title: String = "",
    val description: String = "",
    val startDate: LocalDate,
    val endDate: LocalDate = startDate,
    val allGroups: Boolean = true,
    val groupIds: Set<String> = emptySet(),
    /** The groups a Libur can target, plus any the edited entry still targets that no longer qualify. */
    val groups: List<TargetGroup> = emptyList(),
    val isLoadingGroups: Boolean = false,
    val groupsError: String? = null,
    val showTitleError: Boolean = false,
    val showTargetError: Boolean = false,
    /** A preview or the save is in flight. */
    val isSaving: Boolean = false,
    /** The impact the manager is being asked to accept. */
    val confirmation: CalendarImpact? = null,
) {
    val isEdit: Boolean get() = entryId != null

    /**
     * A Libur that has started: only its title and description can change (KB rule 25). Its dates,
     * target and kind would lift a holiday people are already on, which the server refuses.
     */
    val isLocked: Boolean get() = original?.hasStarted == true

    /** "Berlaku untuk" and its hint belong to a Libur; choosing Kegiatan hides them. */
    val showTarget: Boolean get() = kind == EntryKind.HOLIDAY

    /** The form can be filled and saved: not waiting for the entry, and not stuck on its failure. */
    val isReady: Boolean get() = !isLoadingEntry && loadError == null

    val draft: EntryDraft
        get() = EntryDraft(
            kind = kind,
            title = title,
            description = description,
            startDate = startDate,
            endDate = endDate,
            allGroups = allGroups,
            groupIds = groupIds,
        )
}

sealed interface EntryFormEffect {
    /** Saved: back to the calendar, on the entry's first [date]. */
    data class Saved(val date: LocalDate) : EntryFormEffect

    /** Nothing to save: just close. */
    data object Close : EntryFormEffect

    data class ShowMessage(val message: CalendarMessage) : EntryFormEffect
}
