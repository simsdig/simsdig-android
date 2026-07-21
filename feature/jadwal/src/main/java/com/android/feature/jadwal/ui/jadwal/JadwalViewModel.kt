package com.android.feature.jadwal.ui.jadwal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.domain.usecase.GetSchedulesUseCase
import com.android.feature.jadwal.ui.util.DayOfWeekLabels
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class JadwalViewModel(
    private val getSchedules: GetSchedulesUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(JadwalUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<JadwalEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        load(refresh = false)
    }

    fun refresh() = load(refresh = true)

    fun onDaySelected(day: Int) {
        _uiState.update { it.copy(selectedDay = day) }
    }

    fun onClassSelected(classId: String?) {
        _uiState.update { it.copy(selectedClassId = classId) }
    }

    private fun load(refresh: Boolean) {
        viewModelScope.launch {
            getSchedules(forceRefresh = refresh).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(
                            isLoading = !refresh && it.allEntries.isEmpty(),
                            isRefreshing = refresh,
                            error = null,
                        )
                    }

                    is Resource.Success -> _uiState.update {
                        val entries = result.data.orEmpty()
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            allEntries = entries,
                            selectedDay = pickDay(it.selectedDay, entries),
                            error = null,
                        )
                    }

                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(isLoading = false, isRefreshing = false, error = result.message)
                        }
                        _effect.trySend(
                            JadwalEffect.ShowToast(result.message ?: "Gagal memuat jadwal")
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    /** Keeps the current day if it still has entries, otherwise defaults to the first available day. */
    private fun pickDay(current: Int?, entries: List<ScheduleEntry>): Int? {
        val days = entries.map { it.dayOfWeek }.distinct().sortedBy { DayOfWeekLabels.orderIndex(it) }
        return current?.takeIf { it in days } ?: days.firstOrNull()
    }
}
