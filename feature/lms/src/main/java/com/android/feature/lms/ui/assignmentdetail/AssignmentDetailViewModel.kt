package com.android.feature.lms.ui.assignmentdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.UploadFile
import com.android.feature.lms.domain.usecase.GetAssignmentDetailUseCase
import com.android.feature.lms.domain.usecase.SubmitAssignmentUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AssignmentDetailViewModel(
    private val getAssignmentDetailUseCase: GetAssignmentDetailUseCase,
    private val submitAssignmentUseCase: SubmitAssignmentUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssignmentDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AssignmentDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var assignmentId: String = ""
    private var started = false
    private var pickedFile: UploadFile? = null

    fun load(assignmentId: String) {
        if (started) return
        started = true
        this.assignmentId = assignmentId
        fetch()
    }

    fun pickFile(bytes: ByteArray, fileName: String, mimeType: String) {
        val normalized = SubmissionFileType.normalize(mimeType)
        if (!SubmissionFileType.isAllowed(normalized)) {
            _effect.trySend(
                AssignmentDetailEffect.ShowToast("Format file tidak didukung. Unggah ${SubmissionFileType.LABEL}."),
            )
            return
        }
        pickedFile = UploadFile(bytes, fileName, normalized)
        _uiState.update { it.copy(pickedFileName = fileName) }
    }

    fun retry() = fetch()

    /** Pull-to-refresh: re-fetch this assignment (and the student's submission). */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        fetch()
    }

    fun back() {
        _effect.trySend(AssignmentDetailEffect.NavigateBack)
    }

    private fun fetch() {
        viewModelScope.launch {
            getAssignmentDetailUseCase(assignmentId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = it.assignment == null, error = null) }
                    is Resource.Success -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, assignment = resource.data, error = null) }
                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = resource.message) }
                    else -> Unit
                }
            }
        }
    }

    fun submit() {
        val file = pickedFile
        if (file == null) {
            _effect.trySend(AssignmentDetailEffect.ShowToast("Pilih file jawaban terlebih dahulu"))
            return
        }
        val submissionId = _uiState.value.assignment?.submission?.id
        viewModelScope.launch {
            submitAssignmentUseCase(assignmentId, submissionId, file).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isSubmitting = true) }
                    is Resource.Success -> {
                        pickedFile = null
                        _uiState.update { it.copy(isSubmitting = false, pickedFileName = null) }
                        _effect.trySend(AssignmentDetailEffect.Celebrate)
                        fetch()
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        _effect.trySend(AssignmentDetailEffect.ShowToast(resource.message ?: "Gagal mengumpulkan tugas"))
                    }

                    else -> Unit
                }
            }
        }
    }
}
