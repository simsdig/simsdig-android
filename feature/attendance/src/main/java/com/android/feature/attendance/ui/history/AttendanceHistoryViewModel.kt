package com.android.feature.attendance.ui.history

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

/**
 * Riwayat presensi (Figma "Attendance History"): one month of the reader's own days, newest first,
 * narrowed by status on the device.
 *
 * The whole month is one request: `/me/history` answers at most one row per day and takes a page of
 * up to 100, so a month always fits, and filtering what is already here beats a second round-trip
 * per status — the filter menu then reacts instantly and never disagrees with the list.
 */
class AttendanceHistoryViewModel(
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase
) : ViewModel() {

    companion object {
        /** `/me/history` refuses a larger page; a month is at most 31 rows. */
        internal const val MONTH_PAGE_SIZE = 100
        private const val TAG = "AttendanceHistoryVM"
    }

    private val _uiState = MutableStateFlow(AttendanceHistoryUiState())
    val uiState = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        loadTimeZone()
    }

    /**
     * The school's timezone, so a punch reads the same here as it does on the attendance screen.
     * On failure the formatter falls back to the device zone.
     */
    private fun loadTimeZone() {
        viewModelScope.launch {
            getAttendanceConfigUseCase().collect { resource ->
                when (resource) {
                    is Resource.Success -> _uiState.update { it.copy(timeZoneId = resource.data?.timeZone) }
                    is Resource.Error -> Log.w(TAG, "Timezone unavailable: ${resource.message}")
                    else -> {}
                }
            }
        }
    }

    fun selectMonth(month: YearMonth) {
        if (month == _uiState.value.month) return
        _uiState.update { it.copy(month = month, records = emptyList(), error = null) }
        load()
    }

    fun selectFilter(filter: AttendanceOutcome?) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun refresh() = load()

    private fun load() {
        val month = _uiState.value.month
        // A newer month supersedes the one still loading, so a slow answer cannot land on top of it.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            getAttendanceRecordsUseCase(
                page = 1,
                limit = MONTH_PAGE_SIZE,
                from = month.atDay(1).toString(),
                to = month.atEndOfMonth().toString()
            ).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true) }
                    is Resource.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            records = resource.data.orEmpty().sortedByDescending { record -> record.date },
                            error = null
                        )
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(isLoading = false, error = resource.message ?: "Gagal memuat riwayat presensi")
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }
}
