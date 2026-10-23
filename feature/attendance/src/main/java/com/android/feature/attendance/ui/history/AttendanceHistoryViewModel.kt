package com.android.feature.attendance.ui.history

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceExportUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.ui.submission.AttendanceSubmissionViewModel
import com.android.feature.attendance.util.export.AttendanceExportFormat
import com.android.feature.attendance.util.export.AttendanceExportWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

class AttendanceHistoryViewModel(
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
    private val getAttendanceExportUseCase: GetAttendanceExportUseCase,
    private val exportWriter: AttendanceExportWriter,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    companion object {
        private const val TAG = "AttendanceHistoryVM"

        internal const val EXPORT_REQUESTED = 0.1f
        internal const val EXPORT_RECEIVED = 0.6f

        internal const val EXPORT_FINISH_HOLD_MILLIS = 450L
    }

    private val _uiState = MutableStateFlow(AttendanceHistoryUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceHistoryEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null
    private var exportJob: Job? = null

    init {
        load()
        loadConfig()
    }

    private fun loadConfig() {
        viewModelScope.launch {
            getAttendanceConfigUseCase().collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val config = resource.data ?: return@collect
                        _uiState.update {
                            it.copy(
                                timeZoneId = config.timeZone,
                                today = AttendanceSubmissionViewModel.schoolToday(config),
                                owesToday = config.slots.isNotEmpty() && config.holiday == null
                            )
                        }
                    }
                    is Resource.Error -> Log.w(TAG, "Config unavailable: ${resource.message}")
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

    fun export(format: AttendanceExportFormat) {
        if (exportJob?.isActive == true) return
        val month = _uiState.value.month
        exportJob = viewModelScope.launch {
            _uiState.update { it.copy(export = ExportProgressUi(format, EXPORT_REQUESTED), exportError = null) }
            when (val rows = getAttendanceExportUseCase(month)) {
                is Resource.Success -> {
                    val export = rows.data ?: return@launch failExport("Rekap presensi kosong.")
                    progress(EXPORT_RECEIVED)
                    val file = try {
                        withContext(workDispatcher) { exportWriter.write(format, month, export) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not write the $format download", e)
                        return@launch failExport("File rekap gagal dibuat.")
                    }
                    ensureActive()
                    progress(1f)
                    try {
                        delay(EXPORT_FINISH_HOLD_MILLIS)
                    } catch (e: CancellationException) {
                        file.delete()
                        throw e
                    }
                    _uiState.update { it.copy(export = null) }
                    _effect.trySend(AttendanceHistoryEffect.Share(file, format))
                }
                is Resource.Error -> failExport(
                    if (rows.isOffline) "Tidak ada koneksi internet. Unduhan butuh koneksi." else rows.message ?: "Rekap presensi gagal diunduh."
                )
                else -> failExport("Rekap presensi gagal diunduh.")
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(export = null) }
    }

    fun dismissExportError() {
        _uiState.update { it.copy(exportError = null) }
    }

    private fun progress(value: Float) {
        _uiState.update { state -> state.copy(export = state.export?.copy(progress = value)) }
    }

    private fun failExport(message: String) {
        _uiState.update { it.copy(export = null, exportError = message) }
    }

    private fun load() {
        val month = _uiState.value.month
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            getAttendanceRecordsUseCase.forMonth(month).collect { resource ->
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
