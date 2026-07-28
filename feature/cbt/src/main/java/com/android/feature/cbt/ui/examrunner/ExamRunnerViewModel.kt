package com.android.feature.cbt.ui.examrunner

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.ExamAnswerResponse
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamQuestionType
import com.android.feature.cbt.domain.model.emptyResponseFor
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.domain.usecase.GetMicrophoneStateUseCase
import com.android.feature.cbt.domain.usecase.ReportAppSwitchUseCase
import com.android.feature.cbt.domain.usecase.ReportExamLocationUseCase
import com.android.feature.cbt.domain.usecase.SaveExamAnswersUseCase
import com.android.feature.cbt.domain.usecase.SubmitExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.UploadAudioChunkUseCase
import com.android.feature.cbt.domain.usecase.UploadCameraFrameUseCase
import com.android.feature.cbt.util.LocationService
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime

/** Loads the attempt once (guarded by [started], see the AND-48 view models), ticks its countdown,
 *  debounce-autosaves answers as the student edits them, and submits on request (AND-50). Also
 *  loads the exam's `cameraMode` and polls the microphone mute state (AND-52) — the runner screen's
 *  capture controllers (CameraX / MediaRecorder, both Android-API-bound so they stay in the UI
 *  layer) react to that state and hand captured bytes back via [onCameraFrameCaptured] /
 *  [onAudioChunkCaptured]. Also periodically reports the student's live position (AND-53) — see
 *  [startLocationReporting]. */
class ExamRunnerViewModel(
    private val getExamAttempt: GetExamAttemptUseCase,
    private val getExamDetail: GetExamDetailUseCase,
    private val saveExamAnswers: SaveExamAnswersUseCase,
    private val submitExamAttempt: SubmitExamAttemptUseCase,
    private val reportAppSwitch: ReportAppSwitchUseCase,
    private val uploadCameraFrame: UploadCameraFrameUseCase,
    private val getMicrophoneState: GetMicrophoneStateUseCase,
    private val uploadAudioChunk: UploadAudioChunkUseCase,
    private val reportExamLocation: ReportExamLocationUseCase,
    private val locationService: LocationService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamRunnerUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so a same-frame result + navigate pair is never dropped (see roombooking precedent).
    private val _effect = Channel<ExamRunnerEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var started = false
    private var countdownJob: Job? = null

    // Question ids answered locally since the last successful autosave.
    private val dirtyQuestionIds = mutableSetOf<String>()
    private var debounceJob: Job? = null
    private var isAutosaving = false

    // Guards against piling up overlapping reports if more than one ON_STOP fires before the first
    // request returns (e.g. a rapid background/foreground/background flick).
    private var isReportingAppSwitch = false

    // AND-52: mic mute-state polling, independent of the countdown/attempt-load flows above.
    private var micPollJob: Job? = null
    private var isUploadingCameraFrame = false
    private var isUploadingAudioChunk = false

    // AND-53: periodic live-location reporting, same lifecycle as micPollJob above.
    private var locationReportJob: Job? = null

    fun start(examId: String, attemptId: String) {
        if (started) return
        started = true
        _uiState.update { it.copy(examId = examId, attemptId = attemptId) }
        load(attemptId)
        loadCameraMode(examId)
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
                                appSwitchCount = attempt.appSwitchCount,
                                isAppSwitchLocked = attempt.status == ExamAttemptStatus.LOCKED,
                            )
                        }
                        startCountdown(attempt.deadline)
                        // Only once the true status is known — a resumed SUBMITTED/GRADED/LOCKED
                        // attempt should never poll at all (isLocked, checked at the top of the
                        // loop, would otherwise take one extra tick to catch up from its default).
                        startMicPolling(attemptId)
                        startLocationReporting(attemptId)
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
                    // The server enforces dueAt as a hard wall regardless; finalize here too, so a
                    // student who lets the clock run out still ends up graded instead of stuck
                    // IN_PROGRESS forever. The 30s grace window on both endpoints exists for exactly
                    // this landing-late case.
                    submit()
                    break
                }
                _uiState.update {
                    it.copy(remainingSeconds = remaining, totalSeconds = it.totalSeconds ?: remaining)
                }
                delay(1000)
            }
        }
    }

    /** Independent of [load] — a failure here just leaves [ExamRunnerUiState.cameraMode] at its
     *  default OFF, disabling capture without touching anything the student sees (AND-52 DoD:
     *  capture failures never block the exam). */
    private fun loadCameraMode(examId: String) {
        viewModelScope.launch {
            getExamDetail(examId).collect { result ->
                if (result is Resource.Success) {
                    result.data?.let { detail -> _uiState.update { it.copy(cameraMode = detail.cameraMode) } }
                }
            }
        }
    }

    /** Tracks the committee's mute/unmute toggle (AND-52) for as long as the attempt is
     *  IN_PROGRESS; the runner screen's recording controller reacts to [ExamRunnerUiState.micUnmuted].
     *  A transient poll failure just leaves the last known state in place — the next tick self-heals. */
    private fun startMicPolling(attemptId: String) {
        micPollJob?.cancel()
        micPollJob = viewModelScope.launch {
            while (isActive) {
                if (_uiState.value.isLocked) break
                when (val result = getMicrophoneState(attemptId)) {
                    is Resource.Success -> _uiState.update { it.copy(micUnmuted = result.data ?: false) }
                    else -> Unit
                }
                delay(MIC_POLL_INTERVAL_MS)
            }
        }
    }

    /** Reports the student's live position (AND-53) once immediately and every 5 minutes
     *  thereafter for as long as the attempt stays IN_PROGRESS, so the committee's "Lokasi
     *  Peserta" monitoring view reflects their latest position. Started from the same place and
     *  guarded the same way as [startMicPolling] above. A fix or report failure just skips that
     *  tick and waits for the next one — never surfaced to the student (same reasoning as
     *  [onCameraFrameCaptured]/[onAudioChunkCaptured]). */
    private fun startLocationReporting(attemptId: String) {
        locationReportJob?.cancel()
        locationReportJob = viewModelScope.launch {
            while (isActive) {
                if (_uiState.value.isLocked) break
                val location = locationService.getCurrentLocation()
                if (location != null) {
                    when (val result = reportExamLocation(attemptId, location.latitude, location.longitude)) {
                        is Resource.Error -> Log.w(TAG, "Location report failed: ${result.message}")
                        else -> Unit
                    }
                }
                delay(LOCATION_REPORT_INTERVAL_MS)
            }
        }
    }

    fun selectAnswer(questionId: String, response: ExamAnswerResponse) {
        if (_uiState.value.isLocked) return
        dirtyQuestionIds += questionId
        _uiState.update { it.copy(answers = it.answers + (questionId to response)) }
        scheduleAutosave()
    }

    fun goToQuestion(index: Int) {
        _uiState.update { state ->
            if (index in state.questions.indices) state.copy(currentIndex = index) else state
        }
        // Moving on from a question is a natural commit point — don't make it wait for the debounce.
        if (dirtyQuestionIds.isNotEmpty()) {
            debounceJob?.cancel()
            runAutosaveCycle()
        }
    }

    fun nextQuestion() = goToQuestion(_uiState.value.currentIndex + 1)

    fun previousQuestion() = goToQuestion(_uiState.value.currentIndex - 1)

    private fun scheduleAutosave() {
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(AUTOSAVE_DEBOUNCE_MS)
            runAutosaveCycle()
        }
    }

    /** Fires the actual PATCH in its own coroutine so a later edit's debounce reschedule (which only
     *  cancels the wait) never cancels an already in-flight save. */
    private fun runAutosaveCycle() {
        if (isAutosaving) return
        viewModelScope.launch {
            isAutosaving = true
            try {
                saveDirtyAnswersNow()
            } finally {
                isAutosaving = false
            }
            // Anything dirtied while this save was in flight (or left over on failure) still needs a
            // follow-up, even without another edit to trigger one.
            if (dirtyQuestionIds.isNotEmpty() && !_uiState.value.autosaveBlocked) {
                scheduleAutosave()
            }
        }
    }

    /** Sends whatever is currently dirty, awaited. Used by the debounce cycle and by [submit]'s
     *  pre-finalize flush; PATCH's upsert semantics make concurrent calls harmless if they overlap. */
    private suspend fun saveDirtyAnswersNow() {
        if (dirtyQuestionIds.isEmpty()) return
        val state = _uiState.value
        if (state.autosaveBlocked) return

        val idsToSave = dirtyQuestionIds.toSet()
        val payload = idsToSave.associateWith { state.answers.getValue(it) }

        _uiState.update { it.copy(isSaving = true) }
        when (val result = saveExamAnswers(state.attemptId, payload)) {
            is Resource.Success -> _uiState.update { current ->
                // Only drop ids whose value hasn't changed again since we snapshotted payload above —
                // anything edited mid-flight stays dirty for the next cycle.
                dirtyQuestionIds -= idsToSave.filter { current.answers[it] == payload[it] }.toSet()
                current.copy(isSaving = false, saveError = null)
            }

            is Resource.Error -> _uiState.update {
                it.copy(
                    isSaving = false,
                    saveError = result.message,
                    autosaveBlocked = it.autosaveBlocked || result.message == CbtErrors.ATTEMPT_CLOSED,
                )
            }

            else -> Unit
        }
    }

    /** Submits the attempt, confirmed by the student or fired automatically when time runs out.
     *  Guards against a duplicate call synchronously, before any suspension point. */
    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting || state.isSubmitted) return
        debounceJob?.cancel()
        _uiState.update { it.copy(isSubmitting = true, submitError = null) }

        viewModelScope.launch {
            // Submit carries no body of its own — it grades whatever's already stored server-side —
            // so flush anything still dirty first. Best-effort: proceed to submit regardless of the
            // flush's own outcome, since the deadline (or the student's tap) doesn't wait for it.
            saveDirtyAnswersNow()

            submitExamAttempt(state.attemptId).collect { result ->
                when (result) {
                    is Resource.Loading -> Unit

                    is Resource.Success -> {
                        countdownJob?.cancel()
                        micPollJob?.cancel()
                        locationReportJob?.cancel()
                        _uiState.update { it.copy(isSubmitting = false, isSubmitted = true, submitError = null) }
                        _effect.trySend(ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId))
                    }

                    is Resource.Error -> if (result.message == CbtErrors.ATTEMPT_CLOSED) {
                        // Already SUBMITTED/GRADED server-side (a race, or a previous session already
                        // finished it) — the desired end state is already true, so treat it as done.
                        countdownJob?.cancel()
                        micPollJob?.cancel()
                        locationReportJob?.cancel()
                        _uiState.update { it.copy(isSubmitting = false, isSubmitted = true, submitError = null) }
                        _effect.trySend(ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId))
                    } else {
                        _uiState.update { it.copy(isSubmitting = false, submitError = result.message) }
                    }

                    else -> Unit
                }
            }
        }
    }

    /** Called when the runner screen detects the app was backgrounded (AND-51) — the exam is only
     *  ever the single foreground destination while an attempt is being sat, so an ON_STOP on its
     *  own lifecycle owner means the student actually left the app, not just navigated in-graph. */
    fun onAppBackgrounded() {
        val state = _uiState.value
        if (state.isLoading || state.error != null || state.isLocked || isReportingAppSwitch) return

        isReportingAppSwitch = true
        viewModelScope.launch {
            try {
                when (val result = reportAppSwitch(state.attemptId)) {
                    is Resource.Success -> {
                        val data = result.data ?: return@launch
                        val previousCount = _uiState.value.appSwitchCount
                        _uiState.update { it.copy(appSwitchCount = data.appSwitchCount) }

                        when {
                            // Scored exactly like a normal submit server-side — stop the clock and
                            // route away just as submit()'s own success path does.
                            data.locked -> {
                                countdownJob?.cancel()
                                micPollJob?.cancel()
                                locationReportJob?.cancel()
                                _uiState.update { it.copy(isAppSwitchLocked = true) }
                                _effect.trySend(
                                    ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId, locked = true)
                                )
                            }
                            // Only warn when this report actually moved the count — a no-op response
                            // (enforceIntegrity disabled) leaves it unchanged, per AND-51's DoD.
                            data.appSwitchCount != previousCount -> {
                                // Kept short on purpose — this shows over live exam content, so it
                                // needs to register at a glance rather than be read in full.
                                val message = if (data.remainingWarnings > 0) {
                                    "Pelanggaran terdeteksi! Sisa peringatan: ${data.remainingWarnings}."
                                } else {
                                    "Pelanggaran terakhir! Ujian otomatis terkunci jika terulang."
                                }
                                _effect.trySend(ExamRunnerEffect.ShowAppSwitchWarning(message))
                            }
                        }
                    }
                    // A transient network error, or 400 because the attempt already closed elsewhere
                    // (SUBMITTED/GRADED/LOCKED) — nothing actionable client-side either way; the next
                    // autosave/submit or screen reload will surface the true state if it matters.
                    else -> Unit
                }
            } finally {
                isReportingAppSwitch = false
            }
        }
    }

    /** Called by the runner screen's camera capture controller roughly every 15s while
     *  [ExamRunnerUiState.cameraMode] allows it (AND-52). Fire-and-forget: a dropped frame is
     *  superseded by the next tick, and a failure here must never interrupt the exam (DoD). */
    fun onCameraFrameCaptured(jpegBytes: ByteArray) {
        val state = _uiState.value
        if (state.attemptId.isEmpty() || state.isLocked || isUploadingCameraFrame) return

        isUploadingCameraFrame = true
        viewModelScope.launch {
            try {
                when (val result = uploadCameraFrame(state.attemptId, jpegBytes)) {
                    is Resource.Error -> Log.w(TAG, "Camera frame upload failed: ${result.message}")
                    else -> Unit
                }
            } finally {
                isUploadingCameraFrame = false
            }
        }
    }

    /** Called by the runner screen's recording controller once per microphone chunk captured while
     *  [ExamRunnerUiState.micUnmuted] is true (AND-52). Fire-and-forget, same reasoning as
     *  [onCameraFrameCaptured]. */
    fun onAudioChunkCaptured(webmBytes: ByteArray) {
        val state = _uiState.value
        if (state.attemptId.isEmpty() || state.isLocked || isUploadingAudioChunk) return

        isUploadingAudioChunk = true
        viewModelScope.launch {
            try {
                when (val result = uploadAudioChunk(state.attemptId, webmBytes)) {
                    is Resource.Error -> Log.w(TAG, "Audio chunk upload failed: ${result.message}")
                    else -> Unit
                }
            } finally {
                isUploadingAudioChunk = false
            }
        }
    }

    private companion object {
        const val TAG = "ExamRunnerViewModel"
        const val AUTOSAVE_DEBOUNCE_MS = 800L
        const val MIC_POLL_INTERVAL_MS = 5000L
        const val LOCATION_REPORT_INTERVAL_MS = 5 * 60 * 1000L
    }
}
