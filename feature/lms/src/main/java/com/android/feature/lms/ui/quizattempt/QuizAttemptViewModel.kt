package com.android.feature.lms.ui.quizattempt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.initialResponseFor
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SaveQuizAnswersUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SubmitQuizAttemptUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZonedDateTime

/**
 * Drives one quiz session, in either of two modes:
 * - **taking** ([start] with a quizId) — resume the open attempt or start a new one, edit answers,
 *   debounce-autosave them, and submit;
 * - **review** ([start] with an attemptId) — load a finished attempt read-only.
 *
 * Both land on the same result view once the attempt is no longer IN_PROGRESS, so submitting simply
 * flips the state in place instead of navigating.
 */
class QuizAttemptViewModel(
    private val startQuizAttempt: StartQuizAttemptUseCase,
    private val getQuizAttempt: GetQuizAttemptUseCase,
    private val saveQuizAnswers: SaveQuizAnswersUseCase,
    private val submitQuizAttempt: SubmitQuizAttemptUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizAttemptUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<QuizAttemptEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var started = false
    private var quizId: String? = null
    private var reviewAttemptId: String? = null
    private var countdownJob: Job? = null

    // Question ids edited locally since the last successful autosave.
    private val dirtyQuestionIds = mutableSetOf<String>()
    private var debounceJob: Job? = null
    private var isAutosaving = false

    /** Exactly one of [quizId]/[attemptId] is meaningful; [attemptId] wins when both are present. */
    fun start(quizId: String?, attemptId: String?) {
        if (started) return
        started = true
        this.quizId = quizId
        this.reviewAttemptId = attemptId
        load()
    }

    fun retry() {
        if (_uiState.value.isLoading) return
        load()
    }

    private fun load() {
        val attemptId = reviewAttemptId
        val quiz = quizId
        val source: Flow<Resource<QuizAttemptDetail>> = when {
            !attemptId.isNullOrEmpty() -> getQuizAttempt(attemptId)
            !quiz.isNullOrEmpty() -> startQuizAttempt(quiz)
            else -> {
                _uiState.update { it.copy(isLoading = false, error = "Kuis tidak ditemukan") }
                return
            }
        }

        viewModelScope.launch {
            source.collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true, error = null) }

                    is Resource.Success -> {
                        val attempt = resource.data
                        if (attempt == null) {
                            _uiState.update { it.copy(isLoading = false, error = "Kuis tidak ditemukan") }
                            return@collect
                        }
                        apply(attempt)
                    }

                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = resource.message) }

                    else -> Unit
                }
            }
        }
    }

    private fun apply(attempt: QuizAttemptDetail) {
        // Every question gets an entry, saved or not, so the UI never has to distinguish "no answer
        // yet" from "not loaded" — see initialResponseFor for why ORDERING starts pre-seeded.
        val seeded = attempt.questions.associate { question ->
            question.id to (attempt.answers[question.id] ?: initialResponseFor(question))
        }
        dirtyQuestionIds.clear()
        _uiState.update {
            it.copy(
                isLoading = false,
                error = null,
                attemptId = attempt.id,
                quiz = attempt.quiz,
                status = attempt.status,
                questions = attempt.questions,
                answers = seeded,
                flagged = attempt.flagged,
                grading = attempt.grading,
                totalScore = attempt.totalScore,
                submittedAt = attempt.submittedAt,
                saveError = null,
            )
        }
        if (attempt.status == QuizAttemptStatus.IN_PROGRESS) {
            startCountdown(deadlineOf(attempt))
        } else {
            countdownJob?.cancel()
            _uiState.update { it.copy(remainingSeconds = null) }
        }
    }

    /**
     * `startedAt + durationMinutes` or the quiz's `dueAt`, whichever comes first; null when the quiz
     * is untimed and has no deadline. The server enforces both regardless — this only drives the
     * on-screen countdown and the auto-submit below.
     */
    private fun deadlineOf(attempt: QuizAttemptDetail): ZonedDateTime? {
        val fromDuration = attempt.quiz.durationMinutes?.let { minutes ->
            parseInstantOrNull(attempt.startedAt)?.plusMinutes(minutes.toLong())
        }
        val fromDueAt = parseInstantOrNull(attempt.quiz.dueAt)
        return listOfNotNull(fromDuration, fromDueAt).minOrNull()
    }

    private fun startCountdown(deadline: ZonedDateTime?) {
        countdownJob?.cancel()
        if (deadline == null) {
            _uiState.update { it.copy(remainingSeconds = null) }
            return
        }
        countdownJob = viewModelScope.launch {
            while (isActive) {
                val remaining = Duration.between(ZonedDateTime.now(), deadline).seconds
                if (remaining <= 0) {
                    _uiState.update { it.copy(remainingSeconds = 0, isTimeUp = true) }
                    // The server would refuse further autosaves past the grace window anyway;
                    // finalizing here keeps a student who let the clock run out from being stuck
                    // IN_PROGRESS with answers that never got scored.
                    submit()
                    break
                }
                _uiState.update { it.copy(remainingSeconds = remaining) }
                delay(1000)
            }
        }
    }

    fun onAnswerChange(questionId: String, response: AnswerResponse) {
        if (_uiState.value.isFinished) return
        dirtyQuestionIds += questionId
        _uiState.update { it.copy(answers = it.answers + (questionId to response)) }
        scheduleAutosave()
    }

    fun toggleFlag(questionId: String) {
        if (_uiState.value.isFinished) return
        // The flag rides along with the answer row, so the question has to be part of the next
        // PATCH for the change to reach the server at all.
        dirtyQuestionIds += questionId
        _uiState.update {
            val next = if (questionId in it.flagged) it.flagged - questionId else it.flagged + questionId
            it.copy(flagged = next)
        }
        scheduleAutosave()
    }

    private fun scheduleAutosave() {
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(AUTOSAVE_DEBOUNCE_MS)
            runAutosaveCycle()
        }
    }

    /** Runs the PATCH in its own coroutine so a later edit's reschedule (which only cancels the
     *  wait) never cancels a save already in flight. */
    private fun runAutosaveCycle() {
        if (isAutosaving) return
        viewModelScope.launch {
            isAutosaving = true
            val saved = try {
                saveDirtyAnswersNow()
            } finally {
                isAutosaving = false
            }
            // Anything dirtied while that save was in flight still needs a follow-up, even without
            // another edit to trigger one. Only after a *successful* save though: retrying a
            // rejected one on a timer would spin forever against a closed attempt, and the dirty
            // ids are kept either way, so the next edit (or the pre-submit flush) still sends them.
            if (saved && dirtyQuestionIds.isNotEmpty()) scheduleAutosave()
        }
    }

    /** Sends whatever is currently dirty, awaited. Returns whether the server accepted it. */
    private suspend fun saveDirtyAnswersNow(): Boolean {
        if (dirtyQuestionIds.isEmpty()) return true
        val state = _uiState.value
        if (state.isFinished || state.attemptId.isEmpty()) return false

        val idsToSave = dirtyQuestionIds.toSet()
        val payload = idsToSave.mapNotNull { id -> state.answers[id]?.let { id to it } }.toMap()
        if (payload.isEmpty()) {
            dirtyQuestionIds -= idsToSave
            return true
        }

        _uiState.update { it.copy(isSaving = true) }
        return when (val result = saveQuizAnswers(state.attemptId, payload, state.flagged)) {
            is Resource.Success -> {
                _uiState.update { current ->
                    // Only clear ids whose value hasn't changed again since the snapshot above —
                    // anything edited mid-flight stays dirty for the next cycle.
                    dirtyQuestionIds -= idsToSave.filter { current.answers[it] == payload[it] }.toSet()
                    current.copy(isSaving = false, saveError = null)
                }
                true
            }

            is Resource.Error -> {
                _uiState.update { it.copy(isSaving = false, saveError = result.message) }
                false
            }

            else -> false
        }
    }

    /** Confirmed by the student, or fired automatically when the countdown reaches zero. */
    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting || state.isFinished || state.attemptId.isEmpty()) return
        debounceJob?.cancel()
        _uiState.update { it.copy(isSubmitting = true, submitError = null) }

        viewModelScope.launch {
            // Submit carries no body — it grades whatever is already stored — so flush first.
            // Best-effort: the deadline (or the student's tap) doesn't wait on the flush's outcome.
            saveDirtyAnswersNow()

            submitQuizAttempt(state.attemptId).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        countdownJob?.cancel()
                        val result = resource.data
                        _uiState.update { it.copy(isSubmitting = false, submitError = null) }
                        if (result != null) apply(result)
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(isSubmitting = false, submitError = resource.message)
                    }

                    else -> Unit
                }
            }
        }
    }

    fun back() {
        _effect.trySend(QuizAttemptEffect.NavigateBack)
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }

    private fun parseInstantOrNull(iso: String?): ZonedDateTime? {
        if (iso.isNullOrBlank()) return null
        return try {
            OffsetDateTime.parse(iso).toZonedDateTime()
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val AUTOSAVE_DEBOUNCE_MS = 800L
    }
}
