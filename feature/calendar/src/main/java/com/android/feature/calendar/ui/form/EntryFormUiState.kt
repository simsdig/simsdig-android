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
    /** A preview or the save is in flight. Stays up once saved, while the form closes. */
    val isSaving: Boolean = false,
    /** The save the manager is being asked to confirm. */
    val confirmation: PendingSave? = null,
) {
    val isEdit: Boolean get() = entryId != null

    /** "Berlaku untuk" and its hint belong to a Libur; choosing Kegiatan hides them. */
    val showTarget: Boolean get() = kind == EntryKind.HOLIDAY

    /** The form can be filled and saved: not waiting for the entry, and not stuck on its failure. */
    val isReady: Boolean get() = !isLoadingEntry && loadError == null

    /**
     * The fields take input. Not while a save is out or awaiting its confirmation: what is saved
     * must be what was previewed and confirmed.
     */
    val isEditable: Boolean get() = isReady && !isSaving && confirmation == null

    val draft: EntryDraft
        get() = EntryDraft(
            kind = kind,
            title = title,
            startDate = startDate,
            endDate = endDate,
            allGroups = allGroups,
            groupIds = groupIds,
        )
}

/** A save held for the manager's yes: the [impact] they are shown, and the [draft] it was measured on. */
data class PendingSave(val impact: CalendarImpact, val draft: EntryDraft)

sealed interface EntryFormEffect {
    /** Saved: back to the calendar, on the entry's month; [startDate]..[endDate] are its dates. */
    data class Saved(val startDate: LocalDate, val endDate: LocalDate) : EntryFormEffect

    /** Nothing to save: just close. */
    data object Close : EntryFormEffect

    data class ShowMessage(val message: CalendarMessage) : EntryFormEffect
}
