package com.android.feature.attendance.ui.history

import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord

data class AttendanceHistoryUiState(
    val attendanceRecords: List<AttendanceRecord> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isEndReached: Boolean = false,
    val selectedMonth: Int = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1,
    val selectedYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
    val historyError: String? = null,
    val currentPage: Int = 1,
    /**
     * Outcome totals for the selected month, from GET /attendance/me/recap — the same range the list
     * below is paged from. Null while loading or on failure: the summary hides rather than showing
     * zeroes, which would read as a month of absences.
     */
    val recap: AttendanceRecap? = null,
    /** The period the summary covers, e.g. "Juli 2026". */
    val recapPeriodLabel: String = "",
    /**
     * The school's timezone, so a punch reads the same here as on the attendance screen. Null until
     * config lands (or if it fails), and the formatter falls back to the device's zone.
     */
    val timeZoneId: String? = null
)

sealed interface AttendanceHistoryEffect {
    data object NavigateBack : AttendanceHistoryEffect
}
