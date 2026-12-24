package com.android.feature.lms.ui.quizdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.assessment.location.LocationAccess
import com.android.core.assessment.location.LocationService
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.lms.data.repository.LmsErrors
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptsUseCase
import com.android.feature.lms.domain.usecase.GetQuizDetailUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class QuizDetailViewModel(
    private val getQuizDetailUseCase: GetQuizDetailUseCase,
    private val getQuizAttemptsUseCase: GetQuizAttemptsUseCase,
    private val sessionRepository: SessionRepository,
    private val startQuizAttempt: StartQuizAttemptUseCase,
    private val locationService: LocationService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<QuizDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var quizId: String = ""
    private var started = false
    private var fixJob: Job? = null

    fun load(quizId: String) {
        if (started) return
        started = true
        this.quizId = quizId
        observeRole()
        loadCurrentUser()
        observeLocationNeed()
        loadQuiz()
        loadAttempts()
    }

    // `canExactly`, not `can`: an admin with `manage:all` is not a candidate and must not get a start button.
    private fun observeRole() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(isStudent = ability.canExactly(AccessCatalog.submitCoursework)) }
            }
        }
    }

    // Tells a teammate's live group attempt in `myLastAttempt` from the student's own.
    private fun loadCurrentUser() {
        viewModelScope.launch {
            val userId = sessionRepository.getCachedUserId()
            _uiState.update { it.copy(currentUserId = userId) }
        }
    }

    private fun observeLocationNeed() {
        viewModelScope.launch {
            // Strict mode switched on and seen on a refresh checks the position again (SG-751).
            _uiState.map { it.looksForFix to (it.quiz?.refusesFakeLocation == true) }
                .distinctUntilChanged()
                .collect { (needed, _) ->
                    if (needed) {
                        findLocation()
                    } else {
                        fixJob?.cancel()
                        _uiState.update { it.copy(locationFix = LocationFix.NONE) }
                    }
                }
        }
    }

    // Only opens "Mulai". The start takes its own position, so one found long before the tap is never sent.
    private fun findLocation() {
        val refuses = _uiState.value.quiz?.refusesFakeLocation == true
        fixJob?.cancel()
        _uiState.update { it.copy(locationFix = LocationFix.SEARCHING) }
        fixJob = viewModelScope.launch {
            val location = locationService.getStartLocation(refreshMock = refuses)
            val fix = when {
                location == null -> LocationFix.FAILED
                location.isMock && refuses -> LocationFix.FAKE
                else -> LocationFix.FOUND
            }
            _uiState.update { it.copy(locationFix = fix) }
        }
    }

    fun retryLocation() {
        if (_uiState.value.looksForFix) findLocation()
    }

    fun onLocationAccessChange(access: LocationAccess) = _uiState.update { it.copy(locationAccess = access) }

    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        // A start refused for a fake position comes back here with the old position still shown as found.
        if (_uiState.value.looksForFix && _uiState.value.quiz?.refusesFakeLocation == true) findLocation()
        loadQuiz()
        loadAttempts()
    }

    fun retry() = refresh()

    fun back() {
        _effect.trySend(QuizDetailEffect.NavigateBack)
    }

    // The code is asked only for a fresh start: a code rotated mid-attempt must not lock the student out.
    fun startOrResume() {
        val state = _uiState.value
        if (!state.startEnabled) return
        val live = state.inProgressAttempt
        if (state.quiz?.requiresPasscode == true && live == null) {
            _uiState.update { it.copy(passcodePromptVisible = true, startError = null) }
            return
        }
        // By its id: the page may be out of date, and an attempt that ended meanwhile must not become a new one.
        val target = live?.let { QuizDetailEffect.NavigateToAttempt(it.id) } ?: QuizDetailEffect.NavigateToTaking(quizId)
        _effect.trySend(target)
    }

    fun onPasscodeChange(value: String) {
        _uiState.update { it.copy(passcode = value.uppercase().take(MAX_PASSCODE_LENGTH), startError = null) }
    }

    fun dismissPasscodePrompt() {
        if (_uiState.value.isStarting) return
        _uiState.update { it.copy(passcodePromptVisible = false, startError = null) }
    }

    // Started here, not on the taking screen, so a wrong code returns to this dialog with the code intact.
    fun submitPasscode() {
        val state = _uiState.value
        if (state.isStarting) return
        val code = state.passcode.trim()
        if (code.isEmpty()) {
            _uiState.update { it.copy(startError = ERR_PASSCODE_BLANK) }
            return
        }
        // Switched off under the open dialog: told now rather than after a wait for a fix that cannot come.
        state.locationBlock?.let { block ->
            _uiState.update { it.copy(startError = block.message("Kuis")) }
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
                        resource.data?.let { _effect.send(QuizDetailEffect.NavigateToAttempt(it.id)) }
                    }

                    is Resource.Error -> {
                        _uiState.update {
                            if (LmsErrors.isUnavailable(resource.code)) {
                                it.copy(
                                    isStarting = false,
                                    passcodePromptVisible = false,
                                    passcode = "",
                                    startError = null,
                                    quiz = null,
                                    quizError = resource.message,
                                    isUnavailable = true,
                                )
                            } else {
                                it.copy(isStarting = false, startError = resource.message)
                            }
                        }
                        // The setting went on after this page loaded: read again, it asks for the permission.
                        if (LmsErrors.isLocationNeeded(resource.code) && !_uiState.value.startNeedsLocation) loadQuiz()
                        // The page behind the dialog still shows the position found before the fake app went on.
                        if (LmsErrors.isFakeLocation(resource.message)) {
                            if (_uiState.value.quiz?.refusesFakeLocation == true) {
                                fixJob?.cancel()
                                _uiState.update { it.copy(locationFix = LocationFix.FAKE) }
                            } else {
                                loadQuiz()
                            }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    fun openAttempt(attemptId: String) {
        val attempt = _uiState.value.attempts.firstOrNull { it.id == attemptId }
        // The server opens a live group attempt to its starter only.
        if (attempt?.status == QuizAttemptStatus.IN_PROGRESS && !attempt.isOwn) return
        _effect.trySend(QuizDetailEffect.NavigateToAttempt(attemptId))
    }

    private fun loadQuiz() {
        viewModelScope.launch {
            getQuizDetailUseCase(quizId).collect { resource ->
                _uiState.update { state ->
                    when (resource) {
                        is Resource.Loading -> state.copy(isLoadingQuiz = state.quiz == null, quizError = null)
                        // Sticky: the two reads race, and a quiz read that left before the 404 must not bring it back.
                        is Resource.Success -> if (state.isUnavailable) {
                            state.copy(isLoadingQuiz = false)
                        } else {
                            state.copy(isLoadingQuiz = false, quiz = resource.data, quizError = null)
                        }
                        // Unavailable beats "a failed reload keeps the quiz on screen": the quiz was
                        // scheduled or removed meanwhile, and showing it would offer a start that 404s.
                        is Resource.Error -> if (LmsErrors.isUnavailable(resource.code)) state.copy(
                            isLoadingQuiz = false,
                            isRefreshing = false,
                            quiz = null,
                            quizError = resource.message,
                            isUnavailable = true,
                        ) else state.copy(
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

                        // The quiz read can succeed just before the teacher schedules it: the list's 404 hides it too.
                        is Resource.Error -> if (LmsErrors.isUnavailable(resource.code)) state.copy(
                            isLoadingAttempts = false,
                            isRefreshing = false,
                            quiz = null,
                            quizError = resource.message,
                            isUnavailable = true,
                        ) else state.copy(
                            // `attemptsLoaded` stays false so `canStart` is not offered from an unconfirmed list.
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
        const val MAX_PASSCODE_LENGTH = 64
        const val ERR_PASSCODE_BLANK = "Masukkan kode akses kuis"
    }
}
