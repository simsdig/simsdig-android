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
    val entries: List<CalendarEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val canManage: Boolean = false,
    val dialogDate: LocalDate? = null,
    val deletion: PendingDeletion? = null,
    val isDeleting: Boolean = false,
) {
    val kindsByDate: Map<LocalDate, Set<EntryKind>> by lazy { kindsByDate(entries, month) }

    val selectionOnGrid: LocalDate? get() = selectedDate.takeIf { YearMonth.from(it) == month }

    val dialogEntries: List<CalendarEntry> by lazy { dialogDate?.let { entriesOn(entries, it) }.orEmpty() }

    val showError: Boolean get() = !isLoading && error != null && entries.isEmpty()

    fun canEdit(entry: CalendarEntry): Boolean = canManage

    fun canDelete(entry: CalendarEntry): Boolean = canManage && !entry.hasStarted
}

data class PendingDeletion(val entry: CalendarEntry, val impact: CalendarImpact?)

sealed interface CalendarMessage {
    data class Text(val text: String) : CalendarMessage
    data class Resource(@StringRes val id: Int) : CalendarMessage
}

sealed interface CalendarEffect {
    data class ShowMessage(val message: CalendarMessage) : CalendarEffect

    data class OpenForm(val entryId: String?, val date: LocalDate) : CalendarEffect
}
