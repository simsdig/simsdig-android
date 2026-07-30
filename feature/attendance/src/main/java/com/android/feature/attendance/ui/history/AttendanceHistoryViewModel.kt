package com.android.feature.attendance.ui.history

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecapUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * MVVM (blueprint §3): the legacy MVI events are discrete public functions. Effects stay on the
 * [AttendanceHistoryEffect] Channel. The month/year picker UX is unchanged — only the API
 * underneath moved from month/year query params to an ISO from/to date range, so this class
 * converts the picker's selection into that range before calling the use case.
 */
class AttendanceHistoryViewModel(
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val getAttendanceRecapUseCase: GetAttendanceRecapUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase
) : ViewModel() {

    companion object {
        private const val PAGE_SIZE = 10
        private const val TAG = "AttendanceHistoryVM"
    }

    private val _uiState = MutableStateFlow(AttendanceHistoryUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceHistoryEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadHistory(page = 1)
        loadRecap()
        loadTimeZone()
    }

    /**
     * The school's timezone, so a punch reads the same here as it does on the attendance screen.
     *
     * Both screens used to format stamps in the *device's* zone, which was at least self-consistent;
     * once the attendance screen started using the school's, this one had to follow or the same punch
     * would show two different times on two screens of the same feature. Indonesia spans three zones,
     * so a phone set to WIB looking at a WITA school is one setting away.
     *
     * Fetched rather than passed in, so entering this screen by any route gets the right answer. On
     * failure the formatter falls back to the device zone, which is the old behaviour.
     */
    private fun loadTimeZone() {
        viewModelScope.launch {
            getAttendanceConfigUseCase().collect { resource ->
                when (resource) {
                    is Resource.Success ->
                        _uiState.update { it.copy(timeZoneId = resource.data?.timeZone) }
                    is Resource.Error -> Log.w(TAG, "Timezone unavailable: ${resource.message}")
                    else -> {}
                }
            }
        }
    }

    fun onMonthYearChanged(month: Int, year: Int) {
        _uiState.update {
            it.copy(
                selectedMonth = month,
                selectedYear = year,
                currentPage = 1,
                attendanceRecords = emptyList(),
                isEndReached = false,
                historyError = null,
                // Dropped rather than left showing last month's totals above this month's list.
                recap = null
            )
        }
        loadHistory(page = 1)
        loadRecap()
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoadingMore || state.isLoading || state.isEndReached) return
        loadHistory(page = state.currentPage + 1)
    }

    fun refresh() {
        _uiState.update {
            it.copy(
                attendanceRecords = emptyList(),
                currentPage = 1,
                isEndReached = false,
                historyError = null
            )
        }
        loadHistory(page = 1)
        loadRecap()
    }

    /**
     * Totals for the same month the list is paged from. Best-effort and silent on failure — the list
     * is the page's job, and a missing summary shouldn't produce a second error for the same screen.
     */
    private fun loadRecap() {
        val state = _uiState.value
        val yearMonth = YearMonth.of(state.selectedYear, state.selectedMonth)
        val periodLabel = yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("id", "ID")))
        _uiState.update { it.copy(recapPeriodLabel = periodLabel) }

        viewModelScope.launch {
            getAttendanceRecapUseCase(
                from = yearMonth.atDay(1).toString(),
                to = yearMonth.atEndOfMonth().toString()
            ).collect { resource ->
                when (resource) {
                    is Resource.Success -> _uiState.update { it.copy(recap = resource.data) }
                    is Resource.Error -> Log.w(TAG, "Recap unavailable: ${resource.message}")
                    else -> {}
                }
            }
        }
    }

    private fun loadHistory(page: Int) {
        val state = _uiState.value
        val yearMonth = YearMonth.of(state.selectedYear, state.selectedMonth)
        val from = yearMonth.atDay(1).toString()
        val to = yearMonth.atEndOfMonth().toString()

        viewModelScope.launch {
            getAttendanceRecordsUseCase(
                page = page,
                limit = PAGE_SIZE,
                from = from,
                to = to
            ).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update {
                            if (page == 1) it.copy(isLoading = true)
                            else it.copy(isLoadingMore = true)
                        }
                    }
                    is Resource.Success -> {
                        val newRecords = resource.data ?: emptyList()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                attendanceRecords = if (page == 1) newRecords
                                else it.attendanceRecords + newRecords,
                                isEndReached = newRecords.size < PAGE_SIZE,
                                currentPage = page,
                                historyError = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                historyError = resource.message
                            )
                        }
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }
}
