package com.android.feature.attendance.ui.submission

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.usecase.CancelAttendanceSubmissionUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.domain.usecase.SubmitAttendanceStatusUseCase
import com.android.feature.attendance.util.AttendanceEvidenceUploader
import com.android.feature.attendance.util.AttendancePhoto
import com.android.feature.attendance.util.EvidenceUpload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Files Izin, Sakit, Dinas Luar or Cuti as the reader's own status (KB SG-A-12 rules 26 to 30), and
 * withdraws one before its date arrives (rule 80).
 *
 * Every rule that decides whether a submission stands is the server's: which statuses the reader
 * may use (already narrowed in `/me/config`), the Izin limit, the days without an obligation that a
 * range skips. The form only keeps the reader from asking for what the server is certain to refuse
 * — a date before today, a range for Izin, a range over 92 days, a missing photo the policy demands
 * — and reports the server's own words for everything else.
 */
class AttendanceSubmissionViewModel(
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val submitAttendanceStatusUseCase: SubmitAttendanceStatusUseCase,
    private val cancelAttendanceSubmissionUseCase: CancelAttendanceSubmissionUseCase,
    private val evidenceUploader: AttendanceEvidenceUploader,
    /** Re-encodes a picked photo as JPEG, or null when it cannot be read. Swapped in tests, which have no BitmapFactory. */
    private val prepareEvidence: (ByteArray) -> ByteArray? = AttendancePhoto::evidenceForUpload
) : ViewModel() {

    private val _uiState = MutableStateFlow(AttendanceSubmissionUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceSubmissionEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    /** The evidence, ready to stage: a downscaled photo, or a PDF as it was picked. Kept out of the UI state: it is bytes. */
    private var evidenceBytes: ByteArray? = null

    init {
        load()
    }

    fun retry() = load()

    fun selectStatus(status: AttendanceOutcome) {
        _uiState.update { state ->
            val option = state.statuses.firstOrNull { it.status == status } ?: return@update state
            state.copy(
                selectedStatus = status,
                // Izin is one day (rule 26): the range collapses onto its start.
                toDate = if (option.allowsRange) state.toDate else state.fromDate,
                dateError = null,
                evidenceError = null
            )
        }
    }

    fun onFromDateChanged(date: String) {
        val state = _uiState.value
        if (isBeforeToday(date, state.today)) {
            _uiState.update { it.copy(dateError = PAST_DATE_MESSAGE) }
            return
        }
        _uiState.update {
            it.copy(
                fromDate = date,
                // A range never runs backwards, and Izin never runs at all.
                toDate = if (!it.allowsRange || it.toDate.isBlank() || it.toDate < date) date else it.toDate,
                dateError = null
            )
        }
    }

    fun onToDateChanged(date: String) {
        val state = _uiState.value
        val message = when {
            isBeforeToday(date, state.today) -> PAST_DATE_MESSAGE
            state.fromDate.isNotBlank() && date < state.fromDate -> END_BEFORE_START_MESSAGE
            exceedsMaxRange(state.fromDate, date) -> RANGE_TOO_LONG_MESSAGE
            else -> null
        }
        _uiState.update { if (message != null) it.copy(dateError = message) else it.copy(toDate = date, dateError = null) }
    }

    fun onNoteChanged(note: String) {
        _uiState.update { it.copy(note = note.take(MAX_NOTE_LENGTH)) }
    }

    /**
     * The picked attachment. A photo is re-encoded as the JPEG it is uploaded as and downscaled to
     * fit `/presigned` before it is kept; a PDF is sent as it is, up to [MAX_PDF_BYTES], as iOS sends
     * one. Not stamped: the stamp is the punch photo's (rule 35), and a doctor's note is evidence of
     * something else entirely. A file that cannot be used leaves any earlier one in place.
     */
    fun onEvidenceSelected(uri: Uri, bytes: ByteArray, mimeType: String? = null) {
        if (mimeType == PDF_MIME_TYPE) {
            if (bytes.size > MAX_PDF_BYTES) {
                _uiState.update { it.copy(evidenceError = PDF_TOO_LARGE_MESSAGE) }
                return
            }
            evidenceBytes = bytes
            _uiState.update { it.copy(evidenceUri = uri, isEvidencePdf = true, evidenceError = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isPreparingEvidence = true) }
            val prepared = withContext(Dispatchers.IO) { prepareEvidence(bytes) }
            if (prepared == null) {
                _uiState.update { it.copy(isPreparingEvidence = false, evidenceError = UNREADABLE_EVIDENCE_MESSAGE) }
                return@launch
            }
            evidenceBytes = prepared
            _uiState.update {
                it.copy(isPreparingEvidence = false, evidenceUri = uri, isEvidencePdf = false, evidenceError = null)
            }
        }
    }

    fun removeEvidence() {
        evidenceBytes = null
        _uiState.update { it.copy(evidenceUri = null, isEvidencePdf = false) }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val selected = state.selected ?: run {
            toast("Pilih jenis pengajuan terlebih dahulu.", ToastType.WARNING)
            return
        }
        val from = state.fromDate
        val to = if (selected.allowsRange) state.toDate else from
        val dateError = when {
            from.isBlank() -> "Pilih tanggal terlebih dahulu."
            to.isBlank() -> "Pilih tanggal akhir terlebih dahulu."
            isBeforeToday(from, state.today) -> PAST_DATE_MESSAGE
            to < from -> END_BEFORE_START_MESSAGE
            // Checked before the evidence is staged, which the server would refuse the range after.
            exceedsMaxRange(from, to) -> RANGE_TOO_LONG_MESSAGE
            else -> null
        }
        val evidenceError = if (selected.requiresEvidence && evidenceBytes == null) {
            "Lampiran wajib untuk ${selected.label}."
        } else {
            null
        }
        if (dateError != null || evidenceError != null) {
            _uiState.update { it.copy(dateError = dateError, evidenceError = evidenceError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, dateError = null, evidenceError = null) }

            val photoKey = evidenceBytes?.let { bytes ->
                val staged = if (state.isEvidencePdf) {
                    evidenceUploader.upload(bytes, "bukti_${System.currentTimeMillis()}.pdf", PDF_MIME_TYPE)
                } else {
                    evidenceUploader.upload(bytes, "bukti_${System.currentTimeMillis()}.jpg")
                }
                when (staged) {
                    is EvidenceUpload.Staged -> staged.key
                    EvidenceUpload.Offline -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        toast(OFFLINE_MESSAGE, ToastType.ERROR)
                        return@launch
                    }
                    is EvidenceUpload.Refused -> {
                        _uiState.update { it.copy(isSubmitting = false, evidenceError = staged.message) }
                        toast("Foto bukti gagal diunggah: ${staged.message}", ToastType.ERROR)
                        return@launch
                    }
                }
            }

            val request = AttendanceSubmissionRequest(
                status = selected.status,
                from = from,
                to = to,
                photoKey = photoKey,
                note = state.note.trim().ifBlank { null }
            )
            submitAttendanceStatusUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val written = resource.data.orEmpty()
                        evidenceBytes = null
                        // Back to the form's opening state, so the next report starts as this one did.
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                selectedStatus = it.statuses.firstOrNull()?.status,
                                fromDate = it.today.orEmpty(),
                                toDate = it.today.orEmpty(),
                                note = "",
                                evidenceUri = null,
                                isEvidencePdf = false
                            )
                        }
                        toast(submittedMessage(selected.label, from, to, written), ToastType.SUCCESS)
                        _effect.trySend(AttendanceSubmissionEffect.StatusChanged)
                        loadUpcoming()
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        toast(
                            if (resource.isOffline) OFFLINE_MESSAGE else resource.message ?: "Pengajuan gagal dikirim",
                            ToastType.ERROR
                        )
                    }
                    else -> {}
                }
            }
        }
    }

    fun requestCancel(date: String) {
        _uiState.update { it.copy(pendingCancelDate = date) }
    }

    fun dismissCancel() {
        _uiState.update { it.copy(pendingCancelDate = null) }
    }

    fun confirmCancel() {
        val date = _uiState.value.pendingCancelDate ?: return
        if (_uiState.value.cancellingDate != null) return
        _uiState.update { it.copy(pendingCancelDate = null, cancellingDate = date) }

        viewModelScope.launch {
            cancelAttendanceSubmissionUseCase(date).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.update { state ->
                            state.copy(cancellingDate = null, upcoming = state.upcoming.filterNot { it.date == date })
                        }
                        toast("Pengajuan ${displayDate(date)} dibatalkan.", ToastType.SUCCESS)
                        _effect.trySend(AttendanceSubmissionEffect.StatusChanged)
                        loadUpcoming()
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(cancellingDate = null) }
                        toast(
                            if (resource.isOffline) OFFLINE_MESSAGE else resource.message ?: "Pengajuan gagal dibatalkan",
                            ToastType.ERROR
                        )
                        // A cancel that timed out may still have landed; the list says which.
                        loadUpcoming()
                    }
                    else -> {}
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            getAttendanceConfigUseCase().collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val config = resource.data
                        if (config == null) {
                            _uiState.update { it.copy(isLoading = false, loadError = "Gagal memuat data presensi") }
                            return@collect
                        }
                        val today = schoolToday(config)
                        // The form opens ready to send, as iOS opens it: the first status the server
                        // offers, from today to today. A choice already made survives a reload.
                        _uiState.update {
                            val keepsStatus = config.submittableStatuses.any { option -> option.status == it.selectedStatus }
                            it.copy(
                                isLoading = false,
                                loadError = null,
                                statuses = config.submittableStatuses,
                                today = today,
                                selectedStatus = if (keepsStatus) it.selectedStatus else config.submittableStatuses.firstOrNull()?.status,
                                fromDate = it.fromDate.ifBlank { today.orEmpty() },
                                toDate = it.toDate.ifBlank { today.orEmpty() }
                            )
                        }
                        loadUpcoming()
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(isLoading = false, loadError = resource.message ?: "Gagal memuat data presensi")
                    }
                    else -> {}
                }
            }
        }
    }

    /**
     * The reader's own submissions from today on — the ones they may still withdraw (rule 80). A
     * submission reaches at most 92 days ahead, so one page of 100 holds every day it could have
     * written; the route refuses a larger page outright.
     */
    private fun loadUpcoming() {
        val today = _uiState.value.today ?: return
        val until = runCatching { LocalDate.parse(today).plusDays(UPCOMING_WINDOW_DAYS).toString() }.getOrNull() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingUpcoming = true, upcomingError = null) }
            getAttendanceRecordsUseCase(page = 1, limit = UPCOMING_PAGE_SIZE, from = today, to = until)
                .collect { resource ->
                    when (resource) {
                        is Resource.Success -> _uiState.update {
                            it.copy(
                                isLoadingUpcoming = false,
                                upcoming = ownUpcoming(resource.data.orEmpty(), today)
                            )
                        }
                        is Resource.Error -> {
                            Log.w(TAG, "Upcoming submissions unavailable: ${resource.message}")
                            _uiState.update {
                                it.copy(isLoadingUpcoming = false, upcomingError = resource.message)
                            }
                        }
                        else -> {}
                    }
                }
        }
    }

    private fun toast(message: String, type: ToastType) {
        _effect.trySend(AttendanceSubmissionEffect.ShowToast(message, type))
    }

    companion object {
        private const val TAG = "AttendanceSubmissionVM"

        /** The longest reach of one submission is 92 days; the list looks one day past it. */
        private const val UPCOMING_WINDOW_DAYS = 93L

        /** `/me/history` refuses a `limit` above 100. */
        private const val UPCOMING_PAGE_SIZE = 100

        private const val MAX_NOTE_LENGTH = 300

        /** Core's `SELF_SUBMISSION_MAX_DAYS`: calendar days from start to end, both included (E-170053). */
        private const val MAX_RANGE_DAYS = 92L

        private const val RANGE_TOO_LONG_MESSAGE = "Rentang pengajuan maksimal $MAX_RANGE_DAYS hari."

        private const val END_BEFORE_START_MESSAGE = "Tanggal selesai tidak boleh sebelum tanggal mulai."

        internal const val PDF_MIME_TYPE = "application/pdf"

        /** A PDF goes as it is, so it is capped where a photo is downscaled instead. */
        private const val MAX_PDF_BYTES = 10 * 1024 * 1024

        private const val PDF_TOO_LARGE_MESSAGE = "PDF terlalu besar. Maksimal 10 MB."

        private const val PAST_DATE_MESSAGE =
            "Pengajuan hanya untuk hari ini dan tanggal ke depan. Tanggal yang sudah lewat diisi admin."

        private const val UNREADABLE_EVIDENCE_MESSAGE =
            "Foto tidak bisa dibaca. Pilih foto lain atau ambil dengan kamera."

        private const val OFFLINE_MESSAGE =
            "Tidak ada koneksi. Pengajuan belum terkirim — coba lagi saat online."

        private val DISPLAY_DATE = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", Locale("id", "ID"))

        /** The school's today, off the server's own clock — a phone set to another date cannot move it. */
        internal fun schoolToday(config: AttendanceConfig): String? = runCatching {
            Instant.parse(config.serverTime).atZone(ZoneId.of(config.timeZone)).toLocalDate().toString()
        }.getOrNull()

        /** `yyyy-MM-dd` compares correctly as text, so no parsing is needed to order two dates. */
        internal fun isBeforeToday(date: String, today: String?): Boolean =
            today != null && date.isNotBlank() && date < today

        /** Only the reader's own filings, from today on, earliest first — a letter's or an admin's day is not theirs to cancel. */
        internal fun ownUpcoming(records: List<AttendanceRecord>, today: String): List<AttendanceRecord> =
            records
                .filter { it.statusSource == StatusSource.SELF && it.date >= today }
                .sortedBy { it.date }

        internal fun exceedsMaxRange(from: String, to: String): Boolean = runCatching {
            ChronoUnit.DAYS.between(LocalDate.parse(from), LocalDate.parse(to)) + 1 > MAX_RANGE_DAYS
        }.getOrDefault(false)

        internal fun displayDate(date: String): String =
            runCatching { LocalDate.parse(date).format(DISPLAY_DATE) }.getOrDefault(date)

        /**
         * What the server actually filed, not merely what was asked: a range skips the days that owe
         * nothing and the days a letter or an admin already set (rule 56), so "3 hari" is counted off
         * the rows it answered with.
         */
        internal fun submittedMessage(
            label: String,
            from: String,
            to: String,
            written: List<AttendanceRecord>
        ): String {
            val period = if (from == to) displayDate(from) else "${displayDate(from)} – ${displayDate(to)}"
            return when (val days = written.size) {
                0 -> "$label terkirim untuk $period."
                1 -> "$label tercatat untuk ${displayDate(written.first().date)}."
                else -> "$label tercatat untuk $days hari ($period)."
            }
        }
    }
}
