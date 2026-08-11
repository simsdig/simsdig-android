package com.android.feature.cbt.ui.examresult

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads the submitted attempt (AND-54) via the same [GetExamAttemptUseCase] the runner uses — the
 * server already strips `isCorrect`/`earnedPoints`/`feedback` for a student until GRADED+showResults,
 * this just renders whatever it sends. `showResults`/`showPoints`/`passingScore` live on the exam
 * itself, not the attempt, so they're fetched independently via [GetExamDetailUseCase] — same
 * two-fetch shape as `ExamRunnerViewModel.start()`'s attempt+cameraMode split.
 */
class ExamResultViewModel(
    private val getExamAttempt: GetExamAttemptUseCase,
    private val getExamDetail: GetExamDetailUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamResultUiState())
    val uiState = _uiState.asStateFlow()

    private var started = false
    private var examId: String = ""
    private var attemptId: String = ""

    fun start(examId: String, attemptId: String, locked: Boolean) {
        if (started) return
        started = true
        this.examId = examId
        this.attemptId = attemptId
        _uiState.update { it.copy(navLocked = locked) }
        loadExamConfig()
        loadAttempt()
    }

    fun retry() {
        // A reset attempt was deleted server-side (AND-96) — refetching can only 404 again.
        if (_uiState.value.attemptUnreachable) return
        loadExamConfig()
        loadAttempt()
    }

    /** Independent of [loadAttempt] — a failure here just leaves showResults/showPoints at their
     *  safe-default false, which reads as "results withheld" instead of breaking the screen. */
    private fun loadExamConfig() {
        viewModelScope.launch {
            getExamDetail(examId).collect { result ->
                if (result is Resource.Success) {
                    result.data?.let { detail ->
                        _uiState.update {
                            it.copy(
                                showResults = detail.showResults,
                                showPoints = detail.showPoints,
                                passingScore = detail.passingScore,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun loadAttempt() {
        viewModelScope.launch {
            getExamAttempt(attemptId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true, error = null) }

                    is Resource.Success -> {
                        val attempt = result.data
                        if (attempt == null) {
                            _uiState.update {
                                it.copy(isLoading = false, error = "Data hasil ujian tidak ditemukan")
                            }
                            return@collect
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = null,
                                status = attempt.status,
                                questions = attempt.questions,
                                answers = attempt.answers,
                                answerGrading = attempt.answerGrading,
                                totalScore = attempt.totalScore,
                            )
                        }
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.message,
                            attemptUnreachable = CbtErrors.isAttemptUnreachable(result.message),
                        )
                    }

                    else -> Unit
                }
            }
        }
    }
}
