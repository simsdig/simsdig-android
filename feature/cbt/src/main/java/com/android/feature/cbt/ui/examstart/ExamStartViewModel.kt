package com.android.feature.cbt.ui.examstart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.data.local.CbtDevicePreferences
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.usecase.StartExamAttemptUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Fresh-start-only: reached from the detail screen when the exam requires a passcode. */
class ExamStartViewModel(
    private val startExamAttempt: StartExamAttemptUseCase,
    private val devicePreferences: CbtDevicePreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamStartUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so a same-frame result + navigate pair is never dropped (see roombooking precedent).
    private val _effect = Channel<ExamStartEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var examId: String = ""
    private var started = false

    fun start(examId: String) {
        if (started) return
        started = true
        this.examId = examId
    }

    fun onPasscodeChange(value: String) =
        _uiState.update { it.copy(passcode = value.take(MAX_PASSCODE_LENGTH), submitError = null) }

    fun submit() {
        val state = _uiState.value
        if (state.submitting) return
        if (state.passcode.isBlank()) {
            _uiState.update { it.copy(submitError = "Masukkan kode akses ujian") }
            return
        }

        viewModelScope.launch {
            val deviceId = devicePreferences.getOrCreateDeviceId()
            startExamAttempt(examId = examId, passcode = state.passcode, deviceId = deviceId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(submitting = true, submitError = null) }

                    is Resource.Success -> {
                        _uiState.update { it.copy(submitting = false) }
                        val attemptId = result.data?.attemptId
                        if (attemptId != null) {
                            _effect.trySend(ExamStartEffect.NavigateToRunner(examId, attemptId))
                        } else {
                            _uiState.update { it.copy(submitError = CbtErrors.UNEXPECTED_ERROR) }
                        }
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(submitting = false, submitError = result.message)
                    }

                    else -> Unit
                }
            }
        }
    }

    private companion object {
        const val MAX_PASSCODE_LENGTH = 64
    }
}
