package com.android.feature.violation.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.violation.data.repository.ViolationErrorKind
import com.android.feature.violation.domain.usecase.DeleteViolationReportUseCase
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationReview
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.usecase.GetViolationReportDetailUseCase
import com.android.feature.violation.domain.usecase.ReviewViolationReportUseCase
import com.android.feature.violation.navigation.ViolationRoutes
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ViolationDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val getReportDetail: GetViolationReportDetailUseCase,
    private val deleteReport: DeleteViolationReportUseCase,
    private val reviewReport: ReviewViolationReportUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val violationId: String = savedStateHandle.get<String>(ViolationRoutes.ARG_VIOLATION_ID).orEmpty()

    private val _uiState = MutableStateFlow(ViolationDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ViolationDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        observeManagerAccess()
        load()
    }

    private fun observeManagerAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(isManager = ability.can(AccessCatalog.manageViolation)) }
            }
        }
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val userId = sessionRepository.getCachedUserId()
            getReportDetail(violationId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        // A reload keeps the report on screen; only the first read shows the skeleton.
                        if (it.report == null) it.copy(isLoading = true, error = null) else it
                    }
                    is Resource.Success -> _uiState.update {
                        // A dialog left open over a report that was decided meanwhile could only be refused.
                        val reviewable = resource.data?.canBeReviewedBy(it.isManager) == true
                        it.copy(
                            isLoading = false,
                            report = resource.data,
                            currentUserId = userId,
                            error = null,
                            unavailableMessage = null,
                            showApproveDialog = it.showApproveDialog && reviewable,
                            rejectDialog = if (reviewable) it.rejectDialog else RejectDialogState()
                        )
                    }
                    is Resource.Error -> onLoadFailed(resource)
                    else -> {}
                }
            }
        }
    }

    private fun onLoadFailed(error: Resource.Error<*>) {
        val message = error.message ?: "Gagal memuat laporan"
        _uiState.update {
            when (ViolationErrorKind.of(error.code)) {
                ViolationErrorKind.REPORT_NOT_FOUND, ViolationErrorKind.NOT_REPORTER ->
                    it.copy(isLoading = false, report = null, unavailableMessage = message, error = null)
                else -> it.copy(isLoading = false, error = message)
            }
        }
        if (ViolationErrorKind.of(error.code) == ViolationErrorKind.REPORT_NOT_FOUND) {
            viewModelScope.launch { _effect.send(ViolationDetailEffect.ListIsStale) }
        }
    }

    fun requestDelete() {
        if (!_uiState.value.canDelete || _uiState.value.isActing) return
        _uiState.update { it.copy(showDeleteDialog = true) }
    }

    fun dismissDelete() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(showDeleteDialog = false) }
    }

    fun confirmDelete() {
        val state = _uiState.value
        if (!state.canDelete || state.isActing) return
        viewModelScope.launch {
            deleteReport(violationId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isDeleting = true) }
                    is Resource.Success -> {
                        _uiState.update { it.copy(isDeleting = false, showDeleteDialog = false) }
                        _effect.send(ViolationDetailEffect.Deleted("Laporan berhasil dihapus"))
                    }
                    is Resource.Error -> onDeleteFailed(resource)
                    else -> {}
                }
            }
        }
    }

    private suspend fun onDeleteFailed(error: Resource.Error<*>) {
        val message = error.message ?: "Gagal menghapus laporan"
        _uiState.update { it.copy(isDeleting = false, showDeleteDialog = false) }
        when (ViolationErrorKind.of(error.code)) {
            // A manager decided it while the dialog was open: the screen must show the decision, not a stale Menunggu.
            ViolationErrorKind.REVIEWED_LOCKED -> {
                _effect.send(ViolationDetailEffect.ShowToast(message))
                _effect.send(ViolationDetailEffect.ListIsStale)
                load()
            }
            ViolationErrorKind.REPORT_NOT_FOUND -> {
                _uiState.update { it.copy(report = null, unavailableMessage = message) }
                _effect.send(ViolationDetailEffect.ListIsStale)
            }
            ViolationErrorKind.NOT_REPORTER ->
                _uiState.update { it.copy(report = null, unavailableMessage = message) }
            else -> _effect.send(ViolationDetailEffect.ShowToast(message))
        }
    }

    fun requestApprove() {
        val state = _uiState.value
        if (!state.canReview || state.isActing) return
        _uiState.update { it.copy(showApproveDialog = true) }
    }

    fun dismissApprove() {
        if (_uiState.value.isReviewing) return
        _uiState.update { it.copy(showApproveDialog = false) }
    }

    fun confirmApprove() {
        val state = _uiState.value
        if (!state.showApproveDialog || !state.canReview || state.isActing) return
        review(ViolationReview.Approve)
    }

    fun requestReject() {
        val state = _uiState.value
        if (!state.canReview || state.isActing) return
        _uiState.update { it.copy(rejectDialog = RejectDialogState(isVisible = true)) }
    }

    fun onRejectNoteChange(note: String) {
        if (note.length > ViolationRules.MAX_REVIEW_NOTE_LENGTH) return
        _uiState.update { it.copy(rejectDialog = it.rejectDialog.copy(note = note, error = null)) }
    }

    fun dismissReject() {
        if (_uiState.value.isReviewing) return
        _uiState.update { it.copy(rejectDialog = RejectDialogState()) }
    }

    fun confirmReject() {
        val state = _uiState.value
        if (!state.rejectDialog.isVisible || !state.canReview || state.isActing) return
        val note = state.rejectDialog.note.trim()
        if (note.isEmpty()) {
            _uiState.update { it.copy(rejectDialog = it.rejectDialog.copy(error = "Alasan penolakan wajib diisi")) }
            return
        }
        review(ViolationReview.Reject(note))
    }

    private fun review(decision: ViolationReview) {
        viewModelScope.launch {
            reviewReport(violationId, decision).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isReviewing = true) }
                    is Resource.Success -> {
                        // Shown before the reload lands, so a failed reload cannot leave Menunggu and live buttons behind.
                        _uiState.update {
                            it.copy(
                                isReviewing = false,
                                showApproveDialog = false,
                                rejectDialog = RejectDialogState(),
                                report = it.report?.decided(decision)
                            )
                        }
                        val message = when (decision) {
                            ViolationReview.Approve -> "Laporan disetujui"
                            is ViolationReview.Reject -> "Laporan ditolak"
                        }
                        _effect.send(ViolationDetailEffect.ShowSuccess(message))
                        _effect.send(ViolationDetailEffect.ListIsStale)
                        load()
                    }
                    is Resource.Error -> onReviewFailed(resource)
                    else -> {}
                }
            }
        }
    }

    private suspend fun onReviewFailed(error: Resource.Error<*>) {
        val message = error.message ?: "Gagal meninjau laporan"
        val noteError = error.fieldErrors.firstOrNull { it.field == "note" }?.message
        when (ViolationErrorKind.of(error.code)) {
            // Someone decided it first: the buttons and Menunggu on screen are stale, not merely refused.
            ViolationErrorKind.REVIEW_NOT_PENDING -> {
                _uiState.update {
                    it.copy(isReviewing = false, showApproveDialog = false, rejectDialog = RejectDialogState())
                }
                _effect.send(ViolationDetailEffect.ShowToast(message))
                _effect.send(ViolationDetailEffect.ListIsStale)
                load()
            }
            ViolationErrorKind.REPORT_NOT_FOUND -> {
                _uiState.update {
                    it.copy(
                        isReviewing = false,
                        showApproveDialog = false,
                        rejectDialog = RejectDialogState(),
                        report = null,
                        unavailableMessage = message
                    )
                }
                _effect.send(ViolationDetailEffect.ListIsStale)
            }
            else -> {
                _uiState.update {
                    val keepsNote = it.rejectDialog.isVisible && noteError != null
                    it.copy(
                        isReviewing = false,
                        showApproveDialog = false,
                        rejectDialog = if (keepsNote) it.rejectDialog.copy(error = noteError) else it.rejectDialog
                    )
                }
                if (noteError == null) {
                    _effect.send(ViolationDetailEffect.ShowToast(message))
                    // A timed-out decision may have landed, and a refusal such as a lost manager role or a
                    // locked report means the screen is stale: only Core can say what the report is now.
                    _effect.send(ViolationDetailEffect.ListIsStale)
                    load()
                }
            }
        }
    }

    fun navigateBack() {
        viewModelScope.launch { _effect.send(ViolationDetailEffect.NavigateBack) }
    }
}

private fun ViolationReport.decided(decision: ViolationReview): ViolationReport = when (decision) {
    ViolationReview.Approve -> copy(status = ViolationStatus.APPROVED, reviewNote = null)
    is ViolationReview.Reject -> copy(status = ViolationStatus.REJECTED, reviewNote = decision.note)
}
