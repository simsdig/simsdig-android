package com.android.feature.violation.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.session.SessionRepository
import com.android.feature.violation.data.repository.ViolationErrorKind
import com.android.feature.violation.domain.usecase.DeleteViolationReportUseCase
import com.android.feature.violation.domain.usecase.GetViolationReportDetailUseCase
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
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val violationId: String = savedStateHandle.get<String>(ViolationRoutes.ARG_VIOLATION_ID).orEmpty()

    private val _uiState = MutableStateFlow(ViolationDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ViolationDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        load()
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
                        it.copy(
                            isLoading = false,
                            report = resource.data,
                            currentUserId = userId,
                            error = null,
                            unavailableMessage = null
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
        if (!_uiState.value.canDelete) return
        _uiState.update { it.copy(showDeleteDialog = true) }
    }

    fun dismissDelete() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(showDeleteDialog = false) }
    }

    fun confirmDelete() {
        val state = _uiState.value
        if (!state.canDelete || state.isDeleting) return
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

    fun navigateBack() {
        viewModelScope.launch { _effect.send(ViolationDetailEffect.NavigateBack) }
    }
}
