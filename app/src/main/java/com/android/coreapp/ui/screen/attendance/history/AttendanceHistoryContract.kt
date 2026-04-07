package com.android.coreapp.ui.screen.attendance.history

import com.android.domain.model.attendance.Attendance

data class AttendanceHistoryUiState(
    val attendanceRecords: List<Attendance> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isEndReached: Boolean = false,
    val selectedMonth: Int = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1,
    val selectedYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
    val historyError: String? = null,
    val currentPage: Int = 1
)

sealed interface AttendanceHistoryEvent {
    data object LoadHistory : AttendanceHistoryEvent
    data object LoadMore : AttendanceHistoryEvent
    data object Refresh : AttendanceHistoryEvent
    data class OnMonthYearChanged(val month: Int, val year: Int) : AttendanceHistoryEvent
}

sealed interface AttendanceHistoryEffect {
    data object NavigateBack : AttendanceHistoryEffect
}
