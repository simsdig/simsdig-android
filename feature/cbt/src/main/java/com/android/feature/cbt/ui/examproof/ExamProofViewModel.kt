package com.android.feature.cbt.ui.examproof

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.question.model.isAnswered
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExamProofViewModel(
    private val getExamAttempt: GetExamAttemptUseCase,
    private val getExamDetail: GetExamDetailUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamProofUiState())
    val uiState = _uiState.asStateFlow()

    private var started = false
    private var examId: String = ""
    private var attemptId: String = ""

    fun start(examId: String, attemptId: String) {
        if (started) return
        started = true
        this.examId = examId
        this.attemptId = attemptId
        _uiState.update { it.copy(attemptId = attemptId) }
        loadAttempt()
        loadExam()
    }

    fun retry() {
        val state = _uiState.value
        if (state.attemptUnreachable) return
        if (state.attemptError != null) loadAttempt()
        if (state.examError != null) loadExam()
    }

    private fun loadAttempt() {
        viewModelScope.launch {
            getExamAttempt(attemptId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(attemptLoading = true, attemptError = null) }

                    is Resource.Success -> {
                        val attempt = result.data
                        if (attempt == null) {
                            _uiState.update {
                                it.copy(attemptLoading = false, attemptError = "Data ujian tidak ditemukan")
                            }
                            return@collect
                        }
                        _uiState.update {
                            it.copy(
                                attemptLoading = false,
                                attemptError = null,
                                attemptId = attempt.attemptId,
                                status = attempt.status,
                                studentName = attempt.participantName,
                                nisn = attempt.participantNisn,
                                startedAt = attempt.startedAt,
                                submittedAt = attempt.submittedAt,
                                answeredCount = attempt.questions.count { question ->
                                    attempt.answers[question.id]?.isAnswered(question) == true
                                },
                                questionCount = attempt.questions.size,
                            )
                        }
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(
                            attemptLoading = false,
                            attemptError = result.message,
                            attemptUnreachable = CbtErrors.isAttemptUnreachable(result.message),
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun loadExam() {
        viewModelScope.launch {
            getExamDetail(examId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(examLoading = true, examError = null) }

                    is Resource.Success -> {
                        val detail = result.data
                        _uiState.update {
                            if (detail == null) {
                                it.copy(examLoading = false, examError = "Data ujian tidak ditemukan")
                            } else {
                                it.copy(examLoading = false, examError = null, examTitle = detail.title)
                            }
                        }
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(examLoading = false, examError = result.message)
                    }

                    else -> Unit
                }
            }
        }
    }
}
