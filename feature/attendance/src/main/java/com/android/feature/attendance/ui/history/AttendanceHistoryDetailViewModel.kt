package com.android.feature.attendance.ui.history

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.usecase.CancelAttendanceSubmissionUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.navigation.AttendanceRoutes
import com.android.feature.attendance.ui.AttendancePresenter
import com.android.feature.attendance.ui.badge
import com.android.feature.attendance.ui.components.MapPoint
import com.android.feature.attendance.ui.components.StatusBadgeUi
import com.android.feature.attendance.ui.submission.AttendanceSubmissionViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One gate of the day, as Figma "Card / Masuk" and "Card / Pulang" list it. */
data class GateDetailUi(
    /** "07.32", or "–" when the gate was never punched. */
    val time: String,
    /** "Terlambat" or "Pulang cepat". */
    val deltaLabel: String,
    /** "32 menit", or "–" when there is no punch to measure. */
    val deltaValue: String,
    /** A non-zero lateness or early departure reads in status/warning-text. */
    val isDeltaWarning: Boolean,
    val photo: Any? = null,
    val note: String = NO_VALUE
)

/** Figma "History detail". The map and the periodic section show only when there is data for them. */
data class HistoryDetailUi(
    /** "Jumat, 18 September 2026". */
    val dateLabel: String,
    val badge: StatusBadgeUi,
    val checkIn: GateDetailUi?,
    val checkOut: GateDetailUi?,
    /** The note of a day with no punches (a Sakit, say). */
    val note: String? = null,
    /** "6 dari 8 tercatat". */
    val periodic: String? = null,
    val position: MapPoint? = null,
    /** The approved letter behind a letter's status. */
    val letterNumber: String? = null,
    /** The evidence a self-filed status carries, as a link to open: a photo, or a PDF. */
    val evidence: Any? = null,
    val isEvidencePdf: Boolean = false,
    /** The reader's own filing on a date not yet passed, which they may still withdraw (rule 80). */
    val canCancel: Boolean = false
)

data class AttendanceHistoryDetailUiState(
    val isLoading: Boolean = true,
    val detail: HistoryDetailUi? = null,
    val error: String? = null,
    /** The "Batalkan Laporan?" dialog is up. */
    val isConfirmingCancel: Boolean = false,
    val isCancelling: Boolean = false,
    /** Why the withdrawal was refused, in the "Gagal" dialog until dismissed. */
    val cancelError: String? = null
)

sealed interface AttendanceHistoryDetailEffect {
    /** The day was withdrawn: the list behind re-reads itself and this page closes. */
    data object Cancelled : AttendanceHistoryDetailEffect
}

/**
 * One day of the reader's history (Figma "History detail"), read by its date.
 *
 * The punch photo is the device's own copy — no `/me` payload returns one — so it is there for the
 * days the device still keeps (today's), and the row is left out otherwise, as Figma "History detail
 * (no periodic)" draws it. The punch location and the periodic taps are not in the history row at
 * all, so neither the map nor the periodic section appears until the contract carries them. A
 * declared day shows the letter or the evidence behind it, and a self-filed one not yet passed can be
 * withdrawn here, as on iOS.
 */
class AttendanceHistoryDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
    private val cancelAttendanceSubmissionUseCase: CancelAttendanceSubmissionUseCase,
    private val resolveAssetUrl: ResolveAssetUrlUseCase,
    private val evidenceForDate: suspend (String) -> List<AttendancePunchEvidence>
) : ViewModel() {

    private val date: String = savedStateHandle.get<String>(AttendanceRoutes.DATE_ARG).orEmpty()

    private val _uiState = MutableStateFlow(AttendanceHistoryDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceHistoryDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    init {
        load()
    }

    fun retry() = load()

    fun requestCancel() {
        if (_uiState.value.detail?.canCancel == true) _uiState.update { it.copy(isConfirmingCancel = true) }
    }

    fun dismissCancel() {
        _uiState.update { it.copy(isConfirmingCancel = false) }
    }

    fun dismissCancelError() {
        _uiState.update { it.copy(cancelError = null) }
    }

    /** "Batalkan" in the dialog: withdraws this one date (KB SG-A-12 rule 80). */
    fun confirmCancel() {
        if (_uiState.value.isCancelling) return
        _uiState.update { it.copy(isConfirmingCancel = false, isCancelling = true) }
        viewModelScope.launch {
            cancelAttendanceSubmissionUseCase(date).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(isCancelling = false) }
                        _effect.trySend(AttendanceHistoryDetailEffect.Cancelled)
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(
                            isCancelling = false,
                            cancelError = if (resource.isOffline) {
                                "Tidak ada koneksi. Laporan belum dibatalkan — coba lagi saat online."
                            } else {
                                resource.message ?: "Laporan gagal dibatalkan"
                            }
                        )
                    }
                    else -> {}
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            var zoneId: String? = null
            var today: String? = null
            getAttendanceConfigUseCase().collect { resource ->
                if (resource is Resource.Success) {
                    zoneId = resource.data?.timeZone
                    today = resource.data?.let(AttendanceSubmissionViewModel::schoolToday)
                }
            }
            val evidence = runCatching { evidenceForDate(date) }
                .onFailure { Log.w(TAG, "Local evidence unavailable", it) }
                .getOrDefault(emptyList())
            getAttendanceRecordsUseCase(page = 1, limit = DAY_PAGE_SIZE, from = date, to = date).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val record = resource.data.orEmpty().firstOrNull { it.date == date }
                        if (record == null) {
                            _uiState.update { it.copy(isLoading = false, error = "Tidak ada presensi pada tanggal ini.") }
                            return@collect
                        }
                        val evidenceUrl = record.evidenceKey?.takeIf { it.isNotBlank() }
                            ?.let { key -> (resolveAssetUrl(key) as? Resource.Success)?.data }
                        val detail = detailOf(record, zoneId, evidence).copy(
                            evidence = evidenceUrl,
                            isEvidencePdf = record.isEvidencePdf,
                            canCancel = today?.let(record::isCancellable) == true
                        )
                        _uiState.update { it.copy(isLoading = false, detail = detail) }
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(isLoading = false, error = resource.message ?: "Gagal memuat detail presensi")
                    }
                    else -> {}
                }
            }
        }
    }

    companion object {
        private const val TAG = "AttendanceHistoryDetail"

        /** One row per group; a day never has more than a handful. */
        private const val DAY_PAGE_SIZE = 5

        private val FULL_DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("id", "ID"))

        internal fun detailOf(
            record: AttendanceRecord,
            zoneId: String?,
            evidence: List<AttendancePunchEvidence>
        ): HistoryDetailUi {
            val zone = zoneId.asZoneId()
            val arrivalEvidence = evidence.lastOrNull { it.isCheckIn }
            val departureEvidence = evidence.lastOrNull { !it.isCheckIn }
            val hasPunch = record.checkInAt != null || record.checkOutAt != null
            val dayNote = record.note?.takeIf { it.isNotBlank() }

            val checkIn = GateDetailUi(
                time = record.checkInAt?.displayTime(zone) ?: NO_VALUE,
                deltaLabel = "Terlambat",
                deltaValue = if (record.checkInAt == null) NO_VALUE else AttendancePresenter.durationLabel(record.lateMinutes),
                isDeltaWarning = record.isLate && record.lateMinutes > 0,
                photo = arrivalEvidence?.photoFilePath,
                // The server keeps one note per day; it is shown on the arrival, where it was written
                // unless this device remembers the departure's own.
                note = arrivalEvidence?.note?.takeIf { it.isNotBlank() } ?: dayNote ?: NO_VALUE
            )
            val checkOut = GateDetailUi(
                time = record.checkOutAt?.displayTime(zone) ?: NO_VALUE,
                deltaLabel = "Pulang cepat",
                deltaValue = if (record.checkOutAt == null) NO_VALUE else AttendancePresenter.durationLabel(record.earlyLeaveMinutes),
                isDeltaWarning = record.isEarlyLeave && record.earlyLeaveMinutes > 0,
                photo = departureEvidence?.photoFilePath,
                note = departureEvidence?.note?.takeIf { it.isNotBlank() } ?: NO_VALUE
            )
            return HistoryDetailUi(
                dateLabel = runCatching { LocalDate.parse(record.date).format(FULL_DATE) }.getOrDefault(record.date),
                badge = record.outcome.badge(),
                checkIn = checkIn.takeIf { hasPunch },
                checkOut = checkOut.takeIf { hasPunch },
                note = dayNote.takeIf { !hasPunch },
                letterNumber = record.letterNumber
                    ?.takeIf { it.isNotBlank() && record.statusSource == StatusSource.LETTER }
            )
        }
    }
}
