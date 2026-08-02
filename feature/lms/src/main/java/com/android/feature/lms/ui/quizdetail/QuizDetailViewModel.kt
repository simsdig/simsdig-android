package com.android.feature.lms.ui.quizdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptsUseCase
import com.android.feature.lms.domain.usecase.GetQuizDetailUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The student's quiz overview: the quiz itself plus their own attempt history, which together decide
 * whether the CTA reads "Mulai Mengerjakan", "Lanjutkan" or nothing at all.
 */
class QuizDetailViewModel(
    private val getQuizDetailUseCase: GetQuizDetailUseCase,
    private val getQuizAttemptsUseCase: GetQuizAttemptsUseCase,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<QuizDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var quizId: String = ""
    private var started = false

    fun load(quizId: String) {
        if (started) return
        started = true
        this.quizId = quizId
        observeRole()
        loadQuiz()
        loadAttempts()
    }

    /**
     * `canExactly` rather than `can`: an admin holding `manage:all` administers the course without
     * being one of its candidates, so they get the read-only view instead of a start button they
     * could not use (the server would reject the attempt as "not enrolled" anyway).
     */
    private fun observeRole() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(isStudent = ability.canExactly(AccessCatalog.submitCoursework)) }
            }
        }
    }

    /** Reloads both halves — called on pull-to-refresh and on returning from the taking flow. */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadQuiz()
        loadAttempts()
    }

    fun retry() = refresh()

    fun back() {
        _effect.trySend(QuizDetailEffect.NavigateBack)
    }

    /** One CTA for both cases: the repository decides between resuming and starting. */
    fun startOrResume() {
        _effect.trySend(QuizDetailEffect.NavigateToTaking(quizId))
    }

    fun openAttempt(attemptId: String) {
        val attempt = _uiState.value.attempts.firstOrNull { it.id == attemptId }
        if (attempt?.status == QuizAttemptStatus.IN_PROGRESS) {
            _effect.trySend(QuizDetailEffect.NavigateToTaking(quizId))
        } else {
            _effect.trySend(QuizDetailEffect.NavigateToAttemptResult(attemptId))
        }
    }

    private fun loadQuiz() {
        viewModelScope.launch {
            getQuizDetailUseCase(quizId).collect { resource ->
                _uiState.update { state ->
                    when (resource) {
                        is Resource.Loading -> state.copy(isLoadingQuiz = state.quiz == null, quizError = null)
                        is Resource.Success -> state.copy(isLoadingQuiz = false, quiz = resource.data, quizError = null)
                        // A failed *re*load keeps the quiz on screen — an error page would throw away
                        // facts the student can still read.
                        is Resource.Error -> state.copy(
                            isLoadingQuiz = false,
                            isRefreshing = false,
                            quizError = if (state.quiz == null) resource.message else null,
                        )

                        else -> state
                    }
                }
            }
        }
    }

    private fun loadAttempts() {
        viewModelScope.launch {
            getQuizAttemptsUseCase(quizId).collect { resource ->
                _uiState.update { state ->
                    when (resource) {
                        is Resource.Loading -> state.copy(
                            isLoadingAttempts = state.attempts.isEmpty(),
                            attemptsError = null,
                        )

                        is Resource.Success -> state.copy(
                            isLoadingAttempts = false,
                            isRefreshing = false,
                            attempts = resource.data.orEmpty(),
                            attemptsError = null,
                            attemptsLoaded = true,
                        )

                        // Same reasoning as loadQuiz: only surface the error when there is nothing
                        // to show. `attemptsLoaded` stays false so the start button isn't offered
                        // from a list we could not confirm (it gates `canStart`).
                        is Resource.Error -> state.copy(
                            isLoadingAttempts = false,
                            isRefreshing = false,
                            attemptsError = if (state.attempts.isEmpty()) resource.message else null,
                        )

                        else -> state
                    }
                }
            }
        }
    }
}
