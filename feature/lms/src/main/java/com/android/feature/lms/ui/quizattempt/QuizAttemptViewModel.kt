package com.android.feature.lms.ui.quizattempt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.assessment.integrity.AppLeaveReportGate
import com.android.core.assessment.integrity.backOutFailedMessage
import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.initialResponseFor
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.ReportQuizAppSwitchUseCase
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

class QuizAttemptViewModel(
    private val startQuizAttempt: StartQuizAttemptUseCase,
    private val getQuizAttempt: GetQuizAttemptUseCase,
    private val saveQuizAnswers: SaveQuizAnswersUseCase,
    private val submitQuizAttempt: SubmitQuizAttemptUseCase,
    private val reportAppSwitch: ReportQuizAppSwitchUseCase,
    private val appLeaveGate: AppLeaveReportGate = AppLeaveReportGate(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizAttemptUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<QuizAttemptEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var started = false
    private var quizId: String? = null
    private var reviewAttemptId: String? = null
    private var countdownJob: Job? = null

    private val dirtyQuestionIds = mutableSetOf<String>()
    private var debounceJob: Job? = null
    private var isAutosaving = false

    // ON_STOP can fire again before the first report returns.
    private var isReportingAppSwitch = false

    // A confirmed back-out's own report (SG-273). A leave of the app while it is in flight is held in
    // [missedLeave] and reported if the back-out fails, and a back-out confirmed while a leave is
    // being reported waits for it in [leaveAfterReport].
    private var isReportingBackOut = false
    private var missedLeave = false
    private var leaveAfterReport = false

    // Popping the destination dispatches ON_STOP, which is not a leave of the app.
    private var leavingScreen = false

    // A report that settles while the student is still away leaves re-pinning to their return.
    private var isInForeground = true

    // [attemptId] wins when both are present.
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
        // Every question gets an entry; see initialResponseFor for why ORDERING starts pre-seeded.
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
                appSwitchCount = attempt.appSwitchCount,
            )
        }
        if (attempt.status == QuizAttemptStatus.IN_PROGRESS) {
            startCountdown(deadlineOf(attempt))
        } else {
            countdownJob?.cancel()
            _uiState.update { it.copy(remainingSeconds = null) }
        }
    }

    // The server enforces the deadline regardless; this only drives the countdown and auto-submit.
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
                    // Past the grace window the server refuses autosaves, so finalize here or the
                    // attempt stays IN_PROGRESS and unscored.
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
        // The flag rides along with the answer row, so the question must be in the next PATCH.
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

    // Own coroutine: a later edit's reschedule only cancels the wait, never a save in flight.
    private fun runAutosaveCycle() {
        if (isAutosaving) return
        viewModelScope.launch {
            isAutosaving = true
            val saved = try {
                saveDirtyAnswersNow()
            } finally {
                isAutosaving = false
            }
            // Follow up only after a successful save: retrying a rejected one would spin forever
            // against a closed attempt. The dirty ids stay either way.
            if (saved && dirtyQuestionIds.isNotEmpty()) scheduleAutosave()
        }
    }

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
                    // Ids edited mid-flight stay dirty for the next cycle.
                    dirtyQuestionIds -= idsToSave.filter { current.answers[it] == payload[it] }.toSet()
                    current.copy(isSaving = false, saveError = null)
                }
                true
            }

            is Resource.Error -> {
                // A save in flight when the attempt closed (a lock, mostly) fails; not worth an error.
                _uiState.update { it.copy(isSaving = false, saveError = if (it.isFinished) null else result.message) }
                false
            }

            else -> false
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting || state.isFinished || state.attemptId.isEmpty()) return
        debounceJob?.cancel()
        _uiState.update { it.copy(isSubmitting = true, submitError = null) }

        viewModelScope.launch {
            // Submit grades what is stored, so flush first; best-effort, its outcome never blocks.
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

    // The screen goes only once the back-out is reported; see [BackOutCost] for why it counts.
    fun leave() {
        val state = _uiState.value
        // Popping cancels a submit in flight and the attempt would stay open.
        if (state.isSubmitting || isReportingBackOut || leaveAfterReport) return
        if (!state.integrityActive) {
            leaveScreen()
            return
        }

        _uiState.update { it.copy(isLeaving = true) }
        if (isReportingAppSwitch) {
            leaveAfterReport = true
            return
        }

        isReportingBackOut = true
        viewModelScope.launch {
            var left = false
            try {
                when (val result = reportAppSwitch(state.attemptId)) {
                    is Resource.Success -> {
                        val data = result.data
                        if (data?.locked == true) {
                            _uiState.update { it.copy(appSwitchCount = data.appSwitchCount, isLeaving = false) }
                            lockOut()
                        } else {
                            left = true
                        }
                    }

                    // Any refusal (closed attempt, dead session) is not the student's doing.
                    is Resource.Error -> if (result.isOffline) {
                        _effect.trySend(QuizAttemptEffect.ShowLeaveFailed(backOutFailedMessage("kuis")))
                    } else {
                        left = true
                    }

                    else -> left = true
                }
            } finally {
                isReportingBackOut = false
                if (left) leaveScreen() else stayAfterBackOut(state.attemptId)
            }
        }
    }

    private fun stayAfterBackOut(attemptId: String) {
        _uiState.update { it.copy(isLeaving = false) }
        when {
            !_uiState.value.integrityActive -> Unit
            missedLeave -> {
                missedLeave = false
                reportLeave(attemptId)
            }
            isInForeground -> requestLockTask()
        }
    }

    // isLeaving stays set so the dialog holds its text until the screen is gone.
    private fun leaveScreen() {
        leavingScreen = true
        _effect.trySend(QuizAttemptEffect.Leave)
    }

    // Reported once per leave. An activity recreation's stop never gets here (SG-30, AppLeaveObserver).
    fun onAppBackgrounded() {
        isInForeground = false
        val state = _uiState.value
        if (!state.integrityActive || leavingScreen) return
        if (isReportingBackOut) {
            missedLeave = true
            return
        }
        if (isReportingAppSwitch || !appLeaveGate.tryOpen()) return
        reportLeave(state.attemptId)
    }

    private fun reportLeave(attemptId: String) {
        isReportingAppSwitch = true
        viewModelScope.launch {
            try {
                // A failure has nothing to act on: the next autosave or submit surfaces the state.
                val result = reportAppSwitch(attemptId) as? Resource.Success ?: return@launch
                val data = result.data ?: return@launch
                val previousCount = _uiState.value.appSwitchCount
                _uiState.update { it.copy(appSwitchCount = data.appSwitchCount) }
                when {
                    data.locked -> lockOut()
                    data.appSwitchCount != previousCount -> {
                        val message = if (data.remainingWarnings > 0) {
                            "Pelanggaran terdeteksi! Sisa peringatan: ${data.remainingWarnings}."
                        } else {
                            "Pelanggaran terakhir! Kuis otomatis terkunci jika terulang."
                        }
                        _effect.trySend(QuizAttemptEffect.ShowAppSwitchWarning(message))
                    }
                }
            } finally {
                isReportingAppSwitch = false
                when {
                    leaveAfterReport -> resumeLeave()
                    isInForeground -> requestLockTask()
                }
            }
        }
    }

    // A lock in the meantime keeps the student on its notice instead.
    private fun resumeLeave() {
        leaveAfterReport = false
        _uiState.update { it.copy(isLeaving = false) }
        if (_uiState.value.integrityActive) leave()
    }

    // No re-pin while a report is in flight: it may yet lock the attempt, or the student is leaving.
    fun onAppForegrounded() {
        isInForeground = true
        appLeaveGate.onReturn()
        if (!isReportingAppSwitch && !isReportingBackOut) requestLockTask()
    }

    private fun requestLockTask() {
        if (!_uiState.value.integrityActive) return
        _uiState.update { it.copy(lockTaskRequest = it.lockTaskRequest + 1) }
    }

    // The score stays hidden: a teacher's reset reopens the same answers.
    private fun lockOut() {
        countdownJob?.cancel()
        debounceJob?.cancel()
        dirtyQuestionIds.clear()
        _uiState.update {
            it.copy(status = QuizAttemptStatus.LOCKED, remainingSeconds = null, totalScore = null, saveError = null)
        }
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
