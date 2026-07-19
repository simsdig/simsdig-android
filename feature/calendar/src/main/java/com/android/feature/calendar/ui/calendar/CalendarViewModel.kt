package com.android.feature.calendar.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.usecase.GetCalendarEntriesUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class CalendarViewModel(
    private val getCalendarEntries: GetCalendarEntriesUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<CalendarEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        load(refresh = false)
    }

    fun onPreviousMonth() = goToMonth { it.minusMonths(1) }

    fun onNextMonth() = goToMonth { it.plusMonths(1) }

    /** Switches month and clears the old month's entries so the grid loads fresh (no stale markers). */
    private fun goToMonth(transform: (java.time.YearMonth) -> java.time.YearMonth) {
        _uiState.update {
            it.copy(
                currentMonth = transform(it.currentMonth),
                entries = emptyList(),
                sheetDate = null,
                sheetEntries = emptyList(),
                error = null,
            )
        }
        load(refresh = false)
    }

    fun refresh() = load(refresh = true)

    /** Opens the detail sheet for a tapped day (no-op if that day has no entries). */
    fun onDaySelected(date: LocalDate) {
        val forDay = _uiState.value.entries.filter { it.date == date }
        if (forDay.isEmpty()) return
        _uiState.update { it.copy(sheetDate = date, sheetEntries = forDay) }
    }

    /** Opens the detail sheet for a single agenda entry. */
    fun onEntryClick(entry: CalendarEntry) {
        _uiState.update { it.copy(sheetDate = entry.date, sheetEntries = listOf(entry)) }
    }

    fun onSheetDismiss() {
        _uiState.update { it.copy(sheetDate = null, sheetEntries = emptyList()) }
    }

    private fun load(refresh: Boolean) {
        val month = _uiState.value.currentMonth
        viewModelScope.launch {
            getCalendarEntries(month = month, forceRefresh = refresh).collect { result ->
                // Ignore a stale response if the user paged to another month mid-flight.
                if (_uiState.value.currentMonth != month) return@collect
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(
                            isLoading = !refresh && it.entries.isEmpty(),
                            isRefreshing = refresh,
                            error = null,
                        )
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            entries = result.data.orEmpty(),
                            error = null,
                        )
                    }

                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(isLoading = false, isRefreshing = false, error = result.message)
                        }
                        _effect.trySend(
                            CalendarEffect.ShowToast(result.message ?: "Gagal memuat kalender")
                        )
                    }

                    else -> Unit
                }
            }
        }
    }
}
