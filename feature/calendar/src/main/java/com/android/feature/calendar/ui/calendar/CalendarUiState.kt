package com.android.feature.calendar.ui.calendar

import com.android.feature.calendar.domain.model.CalendarEntry
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    /** Entries for [currentMonth], already sorted by date (see CalendarMappers). */
    val entries: List<CalendarEntry> = emptyList(),
    /** Date whose entries are shown in the detail bottom sheet; null when the sheet is closed. */
    val sheetDate: LocalDate? = null,
    /** Entries shown in the detail bottom sheet. Non-empty drives sheet visibility. */
    val sheetEntries: List<CalendarEntry> = emptyList(),
    val error: String? = null,
) {
    val showSheet: Boolean get() = sheetEntries.isNotEmpty()

    /** Upcoming-agenda list below the grid: same entries, ascending by date. */
    val agenda: List<CalendarEntry> get() = entries

    /** No data to show for the month (and nothing loading / no error) -> empty state. */
    val isEmpty: Boolean get() = !isLoading && error == null && entries.isEmpty()

    /** Error with nothing already on screen -> full error state (otherwise a toast is enough). */
    val showError: Boolean get() = !isLoading && error != null && entries.isEmpty()
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface CalendarEffect {
    data class ShowToast(val message: String) : CalendarEffect
}
