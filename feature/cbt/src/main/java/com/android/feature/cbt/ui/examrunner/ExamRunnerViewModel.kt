package com.android.feature.cbt.ui.examrunner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamAnswerResponse
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamQuestionType
import com.android.feature.cbt.domain.model.emptyResponseFor
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime

/** Loads the attempt once (guarded by [started], see the AND-48 view models) and ticks its countdown. */
class ExamRunnerViewModel(
    private val getExamAttempt: GetExamAttemptUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamRunnerUiState())
    val uiState = _uiState.asStateFlow()

    private var started = false
    private var countdownJob: Job? = null

    fun start(examId: String, attemptId: String) {
        if (started) return
        started = true
        _uiState.update { it.copy(examId = examId, attemptId = attemptId) }
        load(attemptId)
    }

    fun retry() {
        val attemptId = _uiState.value.attemptId
        if (attemptId.isNotEmpty()) load(attemptId)
    }

    private fun load(attemptId: String) {
        viewModelScope.launch {
            getExamAttempt(attemptId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true, error = null) }

                    is Resource.Success -> {
                        val attempt = result.data
                        if (attempt == null) {
                            _uiState.update { it.copy(isLoading = false, error = "Data ujian tidak ditemukan") }
                            return@collect
                        }

                        // ORDERING always has a de facto answer (the order on screen); every other
                        // type starts genuinely empty until the student answers it or a prior
                        // autosave (attempt.answers) already filled it in.
                        val seededAnswers = attempt.questions.associate { question ->
                            val response = attempt.answers[question.id] ?: when (question.type) {
                                ExamQuestionType.ORDERING ->
                                    ExamAnswerResponse.Ordering(question.orderingItems.map { it.id })
                                else -> emptyResponseFor(question.type)
                            }
                            question.id to response
                        }

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = null,
                                questions = attempt.questions,
                                answers = seededAnswers,
                                currentIndex = 0,
                                deadline = attempt.deadline,
                                isReadOnly = attempt.status != ExamAttemptStatus.IN_PROGRESS,
                            )
                        }
                        startCountdown(attempt.deadline)
                    }

                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }

                    else -> Unit
                }
            }
        }
    }

    /** Unscheduled ([deadline] null) attempts never start this — the untimed indicator is static. */
    private fun startCountdown(deadline: LocalDateTime?) {
        countdownJob?.cancel()
        if (deadline == null) return

        countdownJob = viewModelScope.launch {
            while (isActive) {
                val remaining = Duration.between(LocalDateTime.now(), deadline).seconds
                if (remaining <= 0) {
                    _uiState.update { it.copy(remainingSeconds = 0, isTimeUp = true) }
                    break
                }
                _uiState.update {
                    it.copy(remainingSeconds = remaining, totalSeconds = it.totalSeconds ?: remaining)
                }
                delay(1000)
            }
        }
    }

    /**
     * The student confirmed "Selesai Ujian". Locks the runner immediately so nothing more can be
     * changed; sending the actual submission to the server (`POST .../submit`) is AND-50's job.
     */
    fun finish() {
        countdownJob?.cancel()
        _uiState.update { it.copy(isSubmitted = true) }
    }

    fun selectAnswer(questionId: String, response: ExamAnswerResponse) {
        if (_uiState.value.isLocked) return
        _uiState.update { it.copy(answers = it.answers + (questionId to response)) }
    }

    fun goToQuestion(index: Int) {
        _uiState.update { state ->
            if (index in state.questions.indices) state.copy(currentIndex = index) else state
        }
    }

    fun nextQuestion() = goToQuestion(_uiState.value.currentIndex + 1)

    fun previousQuestion() = goToQuestion(_uiState.value.currentIndex - 1)
}
