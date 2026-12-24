package com.android.feature.lms.ui.quizattempt

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.assessment.integrity.AppLeaveReportGate
import com.android.core.assessment.integrity.BackOutCost
import com.android.core.assessment.integrity.LeaveReporter
import com.android.core.assessment.location.LocationService
import com.android.core.common.Resource
import com.android.feature.lms.data.repository.LmsErrors
import com.android.core.common.time.ServerClock
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.initialResponseFor
import com.android.core.question.model.pickLimitRefusalMessage
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.ReportQuizAppSwitchUseCase
import com.android.feature.lms.domain.usecase.ReportQuizLocationUseCase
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
import kotlinx.coroutines.flow.updateAndGet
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
    private val reportLocation: ReportQuizLocationUseCase,
    private val locationService: LocationService,
    private val serverClock: ServerClock,
    private val savedStateHandle: SavedStateHandle,
    private val appLeaveGate: AppLeaveReportGate = AppLeaveReportGate(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizAttemptUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<QuizAttemptEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var started = false
    private var quizId: String? = null
    private var countdownJob: Job? = null
    private var locationReportJob: Job? = null

    private val dirtyQuestionIds = mutableSetOf<String>()
    private var debounceJob: Job? = null
    private var isAutosaving = false

    // Counts the reads of the attempt: a save or a submit sent before a "Coba lagi" must not touch what it read.
    private var loads = 0

    // Refused before its id was known. It may be handed in on the other device meanwhile, and a retry that then
    // started the quiz would spend another attempt.
    private var heldElsewhereOnOpen = false

    // Saved, so a screen Android closed and brought back reads the same attempt again.
    private var openAttemptId: String?
        get() = savedStateHandle[KEY_ATTEMPT_ID]
        set(value) {
            savedStateHandle[KEY_ATTEMPT_ID] = value
        }

    // Only the tap on Mulai starts an attempt. A screen that was brought back may resume the one it started,
    // whose id it can have missed, but never spends the next one (SG-769).
    private var mayStart = false

    private val leaveReporter = LeaveReporter(
        scope = viewModelScope,
        noun = "kuis",
        gate = appLeaveGate,
        host = object : LeaveReporter.Host {
            override val reportsLeaves get() = _uiState.value.integrityActive
            override val attemptOver get() = _uiState.value.isFinished
            override val backOutCounts get() = _uiState.value.integrityActive
            override val isSubmitting get() = _uiState.value.isSubmitting
            override val appSwitchCount get() = _uiState.value.appSwitchCount
            override val backOutCost get() = _uiState.value.backOutCost
            override suspend fun sendReport(reportId: String) = reportAppSwitch(_uiState.value.attemptId, reportId)
            override fun onCountChanged(count: Int) = _uiState.update { it.copy(appSwitchCount = count) }
            override fun onLocked() = lockOut()
            override fun showWarning(message: String) {
                _effect.trySend(QuizAttemptEffect.ShowAppSwitchWarning(message))
            }
            override fun showLeaveFailed(message: String) {
                _effect.trySend(QuizAttemptEffect.ShowLeaveFailed(message))
            }
            override fun onLeavingChanged(confirmedCost: BackOutCost?) =
                _uiState.update { it.copy(leavingCost = confirmedCost) }
            // Asks again the way a back press does.
            override fun confirmLeaveAgain() {
                _effect.trySend(QuizAttemptEffect.NavigateBack)
            }
            override fun leaveScreen() {
                _effect.trySend(QuizAttemptEffect.Leave)
            }
            override fun requestLockTask() = this@QuizAttemptViewModel.requestLockTask()
        },
    )

    // [attemptId] wins when both are present.
    fun start(quizId: String?, attemptId: String?) {
        if (started) return
        started = true
        this.quizId = quizId
        attemptId?.ifEmpty { null }?.let { openAttemptId = it }
        mayStart = savedStateHandle.get<Boolean>(KEY_OPENED) != true
        savedStateHandle[KEY_OPENED] = true
        load()
    }

    fun retry() {
        if (_uiState.value.isLoading) return
        load()
    }

    // [tellHandedIn] when it was handed in under the student's hands: the result would otherwise come unexplained.
    private fun load(tellHandedIn: Boolean = false) {
        val attemptId = openAttemptId
        loads++
        val quiz = quizId
        val source: Flow<Resource<QuizAttemptDetail>> = when {
            !attemptId.isNullOrEmpty() -> getQuizAttempt(attemptId)
            !quiz.isNullOrEmpty() ->
                startQuizAttempt(quiz, reopenLast = heldElsewhereOnOpen, resumeOnly = !mayStart)
            else -> {
                _uiState.update { it.copy(isLoading = false, error = "Kuis tidak ditemukan") }
                return
            }
        }

        viewModelScope.launch {
            source.collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(isLoading = true, error = null, needsLocation = false)
                    }

                    is Resource.Success -> {
                        val attempt = resource.data
                        if (attempt == null) {
                            _uiState.update { it.copy(isLoading = false, error = "Kuis tidak ditemukan") }
                            return@collect
                        }
                        apply(attempt)
                        if (tellHandedIn && _uiState.value.isFinished && !_uiState.value.isLockedOut) {
                            _effect.trySend(QuizAttemptEffect.ShowToast(LmsErrors.QUIZ_ATTEMPT_ALREADY_SUBMITTED))
                        }
                    }

                    is Resource.Error -> {
                        if (LmsErrors.isHeldByAnotherDevice(resource.code)) heldElsewhereOnOpen = true
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = resource.message,
                                isUnavailable = LmsErrors.isUnavailable(resource.code),
                                isAttemptGone = LmsErrors.isAttemptGone(resource.code),
                                needsLocation = LmsErrors.isLocationNeeded(resource.code),
                            )
                        }
                    }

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
        openAttemptId = attempt.id
        _uiState.update {
            it.copy(
                isLoading = false,
                error = null,
                isUnavailable = false,
                isAttemptGone = false,
                attemptId = attempt.id,
                quiz = attempt.quiz,
                status = attempt.status,
                questions = attempt.questions,
                answers = seeded,
                refusedQuestionIds = emptySet(),
                flagged = attempt.flagged,
                grading = attempt.grading,
                totalScore = attempt.totalScore,
                submittedAt = attempt.submittedAt,
                saveError = null,
                appSwitchCount = attempt.appSwitchCount,
                // An open attempt is checked again at once; a finished one shows its result.
                locationBlock = null,
                isCheckingLocation = false,
            )
        }
        if (attempt.status == QuizAttemptStatus.IN_PROGRESS) {
            startCountdown(deadlineOf(attempt))
            startLocationReporting()
        } else {
            countdownJob?.cancel()
            locationReportJob?.cancel()
            _uiState.update { it.copy(remainingSeconds = null) }
        }
        // The resend tick ends while the attempt reloads, so a leave left unsent goes now (SG-480).
        leaveReporter.resendUnsentLeaves()
    }

    // On open, which is what a resume sends, then every few minutes (SG-733). A missing fix or a failed report skips
    // that turn and is never shown: Core gates only the start, and a refused device is told by the next save. The fix
    // is taken as the start takes it, so a classroom without GPS that could start also keeps reporting. A strict quiz
    // reports no fake position: it blocks answering and ends the reports until a "Coba lagi" reads a real one.
    private fun startLocationReporting() {
        locationReportJob?.cancel()
        val attemptId = _uiState.value.attemptId
        val quiz = _uiState.value.quiz?.takeIf { it.requireLocation } ?: return
        locationReportJob = viewModelScope.launch {
            while (isActive) {
                val location = locationService.getStartLocation(refreshMock = quiz.refusesFakeLocation)
                if (location?.isMock == true && quiz.refusesFakeLocation) {
                    blockAnswering(FAKE_LOCATION_BLOCK)
                    break
                }
                // Without a position the block stays: only a real one lifts it.
                if (location == null && _uiState.value.locationBlock != null) {
                    blockAnswering(LmsErrors.LOCATION_UNAVAILABLE)
                    break
                }
                if (location != null) {
                    liftLocationBlock()
                    val result = reportLocation(attemptId, location.latitude, location.longitude)
                    if (result is Resource.Error) Log.w(TAG, "Location report failed: ${result.message}")
                }
                delay(LOCATION_REPORT_INTERVAL_MS)
            }
        }
    }

    // A pending autosave still goes and the clock keeps running.
    private fun blockAnswering(message: String) {
        _uiState.update { it.copy(locationBlock = message, isCheckingLocation = false) }
    }

    private fun liftLocationBlock() {
        if (_uiState.value.locationBlock == null) return
        _uiState.update { it.copy(locationBlock = null, isCheckingLocation = false) }
        leaveReporter.resendUnsentLeaves()
    }

    fun retryLocation() {
        val state = _uiState.value
        if (state.locationBlock == null || state.isCheckingLocation || state.isFinished) return
        _uiState.update { it.copy(isCheckingLocation = true) }
        startLocationReporting()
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
                val remaining = Duration.between(serverClock.now(), deadline.toInstant()).seconds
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
        if (_uiState.value.isFinished || _uiState.value.locationBlock != null) return
        dirtyQuestionIds += questionId
        _uiState.update { it.copy(answers = it.answers + (questionId to response)) }
        scheduleAutosave()
    }

    fun toggleFlag(questionId: String) {
        if (_uiState.value.isFinished || _uiState.value.locationBlock != null) return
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
            val load = loads
            val saved = try {
                saveDirtyAnswersNow()
            } finally {
                isAutosaving = false
            }
            // Follow up only after a successful save: retrying a rejected one would spin forever
            // against a closed attempt. The dirty ids stay either way. An edit made after a reload waited
            // behind this save, whatever became of it.
            if ((saved || load != loads) && dirtyQuestionIds.isNotEmpty()) scheduleAutosave()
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

        val load = loads
        _uiState.update { it.copy(isSaving = true) }
        val result = saveQuizAnswers(state.attemptId, payload, state.flagged, state.isSingleDevice)
        if (load != loads) return false
        return when (result) {
            is Resource.Success -> {
                val refused = result.data.orEmpty() intersect idsToSave
                val updated = _uiState.updateAndGet { current ->
                    // Ids edited mid-flight stay dirty for the next cycle. A refused one leaves the queue
                    // like a stored one: resending it unchanged is refused every time.
                    dirtyQuestionIds -= idsToSave.filter { current.answers[it] == payload[it] }.toSet()
                    current.copy(
                        isSaving = false,
                        saveError = null,
                        // An answer edited while the save was in flight is no longer the one refused.
                        refusedQuestionIds = current.refusedQuestionIds - idsToSave +
                            refused.filter { current.answers[it] == payload[it] },
                    )
                }
                if (refused.any { it in updated.refusedQuestionIds }) {
                    pickLimitRefusalMessage(updated.refusedQuestionIds, updated.questions)?.let {
                        _effect.trySend(QuizAttemptEffect.ShowAnswersRefused(it))
                    }
                }
                leaveReporter.resendUnsentLeaves()
                true
            }

            is Resource.Error -> {
                if (stopOnRefusal(result)) return false
                // A save in flight when the attempt closed (a lock, mostly) fails; not worth an error.
                _uiState.update { it.copy(isSaving = false, saveError = if (it.isFinished) null else result.message) }
                false
            }

            else -> false
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting || state.isFinished || state.attemptId.isEmpty() || state.error != null) return
        val load = loads
        debounceJob?.cancel()
        _uiState.update { it.copy(isSubmitting = true, submitError = null) }

        viewModelScope.launch {
            // Submit grades what is stored, so flush first; best-effort, its outcome never blocks.
            saveDirtyAnswersNow()
            // Refused on this phone, by this save or an autosave next to it, so the submit would be too; and
            // after a retry the student is answering again.
            if (load != loads || _uiState.value.error != null) return@launch

            submitQuizAttempt(state.attemptId, state.isSingleDevice).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        countdownJob?.cancel()
                        val result = resource.data
                        _uiState.update { it.copy(isSubmitting = false, submitError = null) }
                        if (result != null) apply(result)
                    }

                    is Resource.Error -> if (load == loads && !stopOnRefusal(resource)) {
                        _uiState.update { it.copy(isSubmitting = false, submitError = resource.message) }
                    }

                    else -> Unit
                }
            }
        }
    }

    // The attempt went to another device mid-quiz (SG-731), or is over: handed in or locked elsewhere, or deleted
    // (SG-769). The questions go, so the screen shows the error with "Coba lagi", and the edits not yet sent with
    // them: written later they could overwrite the other device's. The retry reads the attempt again, which is what
    // takes it back on the phone a teacher released. One that is over is read again at once, for its result.
    private fun stopOnRefusal(refusal: Resource.Error<*>): Boolean {
        val isOver = LmsErrors.isAttemptOver(refusal.code)
        if (!isOver && !LmsErrors.isDeviceRefusal(refusal.code)) return false
        // A lock or a hand-in that landed meanwhile is the state to show.
        if (_uiState.value.isFinished) return false
        countdownJob?.cancel()
        locationReportJob?.cancel()
        debounceJob?.cancel()
        dirtyQuestionIds.clear()
        _uiState.update {
            it.copy(
                error = refusal.message,
                questions = emptyList(),
                answers = emptyMap(),
                flagged = emptySet(),
                refusedQuestionIds = emptySet(),
                remainingSeconds = null,
                isTimeUp = false,
                isSaving = false,
                isSubmitting = false,
                saveError = null,
                submitError = null,
            )
        }
        if (isOver) load(tellHandedIn = true)
        return true
    }

    fun back() {
        _effect.trySend(QuizAttemptEffect.NavigateBack)
    }

    fun leave() = leaveReporter.leave()

    fun onAppBackgrounded() = leaveReporter.onAppBackgrounded()

    fun onAppForegrounded() = leaveReporter.onAppForegrounded()

    private fun requestLockTask() {
        if (!_uiState.value.integrityActive) return
        _uiState.update { it.copy(lockTaskRequest = it.lockTaskRequest + 1) }
    }

    // The score stays hidden: a teacher's reset reopens the same answers.
    private fun lockOut() {
        countdownJob?.cancel()
        locationReportJob?.cancel()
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
        const val TAG = "QuizAttempt"

        // Named apart from the route's own arguments, which share the handle.
        const val KEY_ATTEMPT_ID = "openAttemptId"
        const val KEY_OPENED = "attemptScreenOpened"

        const val AUTOSAVE_DEBOUNCE_MS = 800L

        // The exam's interval, which is also the web's.
        const val LOCATION_REPORT_INTERVAL_MS = 5 * 60_000L

        const val FAKE_LOCATION_BLOCK =
            "Lokasi palsu terdeteksi, jadi kamu belum bisa menjawab. Matikan aplikasi lokasi palsu di HP-mu, lalu " +
                "ketuk Coba lagi. Jawaban yang sudah kamu isi tidak hilang, waktu tetap berjalan, dan kuis tetap " +
                "bisa dikumpulkan."
    }
}
