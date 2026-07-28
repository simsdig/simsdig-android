package com.android.feature.attendance.ui.history

import com.android.feature.attendance.domain.model.AttendanceRecord

data class AttendanceHistoryUiState(
    val attendanceRecords: List<AttendanceRecord> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isEndReached: Boolean = false,
    val selectedMonth: Int = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1,
    val selectedYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
    val historyError: String? = null,
    val currentPage: Int = 1
)

sealed interface AttendanceHistoryEffect {
    data object NavigateBack : AttendanceHistoryEffect
}
