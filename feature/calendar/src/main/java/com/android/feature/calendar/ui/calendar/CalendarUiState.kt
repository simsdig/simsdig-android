package com.android.feature.calendar.ui.calendar

import androidx.annotation.StringRes
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.entriesOn
import com.android.feature.calendar.domain.model.kindsByDate
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val today: LocalDate,
    val month: YearMonth = YearMonth.from(today),
    val selectedDate: LocalDate = today,
    /** Every entry touching [month], in the server's order (start date, then creation). */
    val entries: List<CalendarEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    /** Holds `manage:school-calendar`: the FAB, the pencil and the trash. */
    val canManage: Boolean = false,
    /** The entry whose detail sheet is open. */
    val openEntry: CalendarEntry? = null,
    /** The delete waiting for the manager's answer. */
    val deletion: PendingDeletion? = null,
    /** A delete preview or the delete itself is in flight. */
    val isDeleting: Boolean = false,
) {
    val kindsByDate: Map<LocalDate, Set<EntryKind>> get() = kindsByDate(entries, month)

    val selectedEntries: List<CalendarEntry> get() = entriesOn(entries, selectedDate)

    val isSelectedToday: Boolean get() = selectedDate == today

    /** Nothing to show and the load failed: the list area says so and offers a retry. */
    val showError: Boolean get() = !isLoading && error != null && entries.isEmpty()

    /** A Libur that has started can no longer be deleted (rules 20 to 22), so it has no trash. */
    fun canDelete(entry: CalendarEntry): Boolean = canManage && !entry.hasStarted
}

/** The confirmation of a delete. [impact] is null for a Kegiatan, which moves nobody. */
data class PendingDeletion(val entry: CalendarEntry, val impact: CalendarImpact?)

/** A one-line message: the server's own words, or one of ours. */
sealed interface CalendarMessage {
    data class Text(val text: String) : CalendarMessage
    data class Resource(@StringRes val id: Int) : CalendarMessage
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface CalendarEffect {
    data class ShowMessage(val message: CalendarMessage) : CalendarEffect

    /** Opens the form: to edit [entryId], or to add an entry on [date]. */
    data class OpenForm(val entryId: String?, val date: LocalDate) : CalendarEffect
}
