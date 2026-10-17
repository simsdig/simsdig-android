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

/**
 * Riwayat presensi (Figma "Attendance History"): one month of the reader's own days, newest first,
 * narrowed by status on the device, and downloaded as PDF, Excel or CSV (KB SG-A-12 rule 70).
 *
 * The whole month is one request: `/me/history` answers at most one row per day and takes a page of
 * up to 100, so a month always fits, and filtering what is already here beats a second round-trip
 * per status — the filter menu then reacts instantly and never disagrees with the list.
 *
 * @param workDispatcher where a download is laid out: building a PDF or zipping a sheet is CPU work.
 */
class AttendanceHistoryViewModel(
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
    private val getAttendanceExportUseCase: GetAttendanceExportUseCase,
    private val exportWriter: AttendanceExportWriter,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    companion object {
        private const val TAG = "AttendanceHistoryVM"

        /**
         * Where the bar stands once the request is sent and once its rows are back. The answer is a
         * few kilobytes of JSON with no length announced, so its bytes give no fraction worth showing;
         * the phases are the honest measure, and waiting on the server is most of the time.
         */
        internal const val EXPORT_REQUESTED = 0.1f
        internal const val EXPORT_RECEIVED = 0.6f

        /** How long a full bar stays up before the share sheet, so it is seen filled before it goes. */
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

    /**
     * The school's timezone, so a punch reads the same here as it does on the attendance screen, and
     * its today, so a day still owing a punch leads the list. On failure the formatter falls back to
     * the device zone and there is no today row.
     */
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

    /**
     * Figma "History (download)": the month's own rows from `/me/export/rows`, laid out on the phone
     * as the web lays them out in the browser, then handed to the share sheet. The month is read once,
     * so the file is the one asked for even if the picker moves behind the dialog.
     */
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
                    // A Batal tapped while the file was built stops it here, before the share sheet.
                    ensureActive()
                    progress(1f)
                    try {
                        delay(EXPORT_FINISH_HOLD_MILLIS)
                    } catch (e: CancellationException) {
                        // A Batal in the hold leaves no finished file behind.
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

    /** "Batal" on the preparing dialog: stops the request or the build, with no error shown. */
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
        // A newer month supersedes the one still loading, so a slow answer cannot land on top of it.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // Offline, a month read before comes back from its saved copy; one never read fails
            // here as usual, with the retry (KB SG-A-12 rules 101 and 103).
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
