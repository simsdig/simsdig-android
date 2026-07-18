package com.android.feature.attendance.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * MVVM (blueprint §3): the legacy MVI events are discrete public functions. Effects stay on the
 * [AttendanceHistoryEffect] Channel.
 */
class AttendanceHistoryViewModel(
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase
) : ViewModel() {

    companion object {
        private const val PAGE_SIZE = 10
    }

    private val _uiState = MutableStateFlow(AttendanceHistoryUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceHistoryEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadHistory(page = 1)
    }

    fun onMonthYearChanged(month: Int, year: Int) {
        _uiState.update {
            it.copy(
                selectedMonth = month,
                selectedYear = year,
                currentPage = 1,
                attendanceRecords = emptyList(),
                isEndReached = false,
                historyError = null
            )
        }
        loadHistory(page = 1)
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
    }

    private fun loadHistory(page: Int) {
        val state = _uiState.value
        viewModelScope.launch {
            getAttendanceRecordsUseCase(
                page = page,
                limit = PAGE_SIZE,
                month = state.selectedMonth,
                year = state.selectedYear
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
