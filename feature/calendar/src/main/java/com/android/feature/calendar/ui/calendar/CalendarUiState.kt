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
    /** Holds `manage:school-calendar`: the FAB, and the pencil and trash in the date modal. */
    val canManage: Boolean = false,
    /** The date whose modal is open, listing its entries. */
    val dialogDate: LocalDate? = null,
    /** The delete waiting for the manager's answer. The date modal hides behind it. */
    val deletion: PendingDeletion? = null,
    /** A delete preview or the delete itself is in flight. */
    val isDeleting: Boolean = false,
) {
    val kindsByDate: Map<LocalDate, Set<EntryKind>> by lazy { kindsByDate(entries, month) }

    /**
     * The selection as the grid draws it: a month move keeps [selectedDate], so it is drawn only
     * while its own month is shown, and comes back when that month does.
     */
    val selectionOnGrid: LocalDate? get() = selectedDate.takeIf { YearMonth.from(it) == month }

    /** The entries the open modal lists, followed live so a delete or a refresh shows at once. */
    val dialogEntries: List<CalendarEntry> by lazy { dialogDate?.let { entriesOn(entries, it) }.orEmpty() }

    /** Nothing to show and the load failed: the area under the month says so and offers a retry. */
    val showError: Boolean get() = !isLoading && error != null && entries.isEmpty()

    /**
     * A Libur that has started can no longer be changed or deleted from the app (the design draws it
     * like the view-only modal), and a Kegiatan or a Libur still ahead can.
     */
    fun canChange(entry: CalendarEntry): Boolean = canManage && !entry.hasStarted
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
