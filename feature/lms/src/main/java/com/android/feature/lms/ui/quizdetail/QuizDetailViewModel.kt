package com.android.feature.lms.ui.quizdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptsUseCase
import com.android.feature.lms.domain.usecase.GetQuizDetailUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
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
    private val startQuizAttempt: StartQuizAttemptUseCase,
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

    /**
     * One CTA for both cases: the repository decides between resuming and starting. A quiz that
     * needs an access code asks for it first, but only for a fresh start — an open attempt is
     * resumed without one, so a code rotated mid-attempt never locks the student out of it.
     */
    fun startOrResume() {
        val state = _uiState.value
        if (state.quiz?.requiresPasscode == true && state.inProgressAttempt == null) {
            _uiState.update { it.copy(passcodePromptVisible = true, startError = null) }
            return
        }
        _effect.trySend(QuizDetailEffect.NavigateToTaking(quizId))
    }

    fun onPasscodeChange(value: String) {
        _uiState.update { it.copy(passcode = value.uppercase().take(MAX_PASSCODE_LENGTH), startError = null) }
    }

    fun dismissPasscodePrompt() {
        if (_uiState.value.isStarting) return
        _uiState.update { it.copy(passcodePromptVisible = false, startError = null) }
    }

    /**
     * Starts the attempt here, with the code, rather than on the taking screen: a wrong code has to
     * come back to this dialog with the entered code intact (as on the exam's start page). Once the
     * start succeeds the taking screen resumes the attempt it created.
     */
    fun submitPasscode() {
        val state = _uiState.value
        if (state.isStarting) return
        val code = state.passcode.trim()
        if (code.isEmpty()) {
            _uiState.update { it.copy(startError = ERR_PASSCODE_BLANK) }
            return
        }
        _uiState.update { it.copy(isStarting = true, startError = null) }
        viewModelScope.launch {
            startQuizAttempt(quizId, code).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(isStarting = false, passcodePromptVisible = false, passcode = "")
                        }
                        _effect.send(QuizDetailEffect.NavigateToTaking(quizId))
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(isStarting = false, startError = resource.message)
                    }

                    else -> Unit
                }
            }
        }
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

    private companion object {
        /** The server caps the code at 64 characters; the real one is 6 letters. */
        const val MAX_PASSCODE_LENGTH = 64
        const val ERR_PASSCODE_BLANK = "Masukkan kode akses kuis"
    }
}
