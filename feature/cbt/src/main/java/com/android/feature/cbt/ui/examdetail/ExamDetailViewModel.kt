package com.android.feature.cbt.ui.examdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.data.local.CbtDevicePreferences
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.domain.usecase.StartExamAttemptUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExamDetailViewModel(
    private val getExamDetail: GetExamDetailUseCase,
    private val startExamAttempt: StartExamAttemptUseCase,
    private val devicePreferences: CbtDevicePreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamDetailUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so a same-frame result + navigate pair is never dropped (see roombooking precedent).
    private val _effect = Channel<ExamDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var examId: String = ""
    private var started = false

    /** Called once with the nav args carried over from the exam list. */
    fun start(
        examId: String,
        displayStatus: ExamDisplayStatus,
        attemptStatus: ExamAttemptStatus?,
        attemptId: String?,
    ) {
        if (started) return
        started = true
        this.examId = examId
        _uiState.update {
            it.copy(displayStatus = displayStatus, attemptStatus = attemptStatus, attemptId = attemptId)
        }
        load()
    }

    fun retry() = load()

    private fun load() {
        viewModelScope.launch {
            getExamDetail(examId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true, error = null) }

                    is Resource.Success -> _uiState.update {
                        it.copy(isLoading = false, exam = result.data, error = null)
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(isLoading = false, error = result.message)
                    }

                    else -> Unit
                }
            }
        }
    }

    /**
     * Resumes an in-progress attempt or starts a fresh one directly when no passcode is required;
     * hands off to the passcode screen only when the exam actually gates on one (AND-48).
     */
    fun onPrimaryAction() {
        val state = _uiState.value
        when (state.primaryAction) {
            ExamDetailAction.RESUME -> attemptStart(passcode = null)
            ExamDetailAction.VIEW_RESULT -> _effect.trySend(
                ExamDetailEffect.NavigateToResult(
                    examId = examId,
                    attemptId = state.attemptId.orEmpty(),
                    locked = state.attemptStatus == ExamAttemptStatus.LOCKED,
                )
            )
            ExamDetailAction.START -> if (state.exam?.requiresPasscode == true) {
                _effect.trySend(ExamDetailEffect.NavigateToPasscode(examId))
            } else {
                attemptStart(passcode = null)
            }
            null -> Unit
        }
    }

    private fun attemptStart(passcode: String?) {
        viewModelScope.launch {
            val deviceId = devicePreferences.getOrCreateDeviceId()
            startExamAttempt(examId = examId, passcode = passcode, deviceId = deviceId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(starting = true, startError = null) }

                    is Resource.Success -> {
                        _uiState.update { it.copy(starting = false) }
                        val attemptId = result.data?.attemptId
                        if (attemptId != null) {
                            _effect.trySend(ExamDetailEffect.NavigateToRunner(examId, attemptId))
                        } else {
                            _uiState.update { it.copy(startError = CbtErrors.UNEXPECTED_ERROR) }
                        }
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(starting = false, startError = result.message)
                    }

                    else -> Unit
                }
            }
        }
    }
}
