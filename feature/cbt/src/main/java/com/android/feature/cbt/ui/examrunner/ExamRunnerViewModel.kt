package com.android.feature.cbt.ui.examrunner

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import com.android.core.question.model.QuestionType
import com.android.core.question.model.emptyResponseFor
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.domain.usecase.GetMicrophoneStateUseCase
import com.android.feature.cbt.domain.usecase.ReportAppSwitchUseCase
import com.android.feature.cbt.domain.usecase.ReportExamLocationUseCase
import com.android.feature.cbt.domain.usecase.ReportIntegrityViolationUseCase
import com.android.feature.cbt.domain.usecase.SaveExamAnswersUseCase
import com.android.feature.cbt.domain.usecase.SubmitExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.UploadAudioChunkUseCase
import com.android.feature.cbt.domain.usecase.UploadCameraFrameUseCase
import com.android.feature.cbt.util.DeviceIntegrityChecker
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
    private val reportIntegrityViolation: ReportIntegrityViolationUseCase,
    private val integrityChecker: DeviceIntegrityChecker,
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

    // AND-59: exactly one violation per leave. A single departure can dispatch several ON_STOPs
    // (an activity recreate, an OEM's overview animation), and each report increments a counter
    // server-side, so a second report is refused until the student has actually come back —
    // [onAppForegrounded] — and never fires inside the coalescing window below either, which
    // covers a stop/start/stop flicker that technically did pass through the foreground.
    private var awaitingForeground = false
    private var lastAppSwitchReportAtMs = 0L

    // AND-52: mic mute-state polling, independent of the countdown/attempt-load flows above.
    private var micPollJob: Job? = null
    private var isUploadingCameraFrame = false
    private var isUploadingAudioChunk = false

    // AND-53: periodic live-location reporting, same lifecycle as micPollJob above.
    private var locationReportJob: Job? = null

    // AND-64/AND-65: device-integrity monitoring for the duration of the attempt, same lifecycle
    // again. Started only once enforceIntegrity is known (see [loadExamSettings]).
    private var integrityJob: Job? = null

    // One report per distinct signal per attempt. The monitor re-emits the full picture on every
    // change — a display unplugged while an accessibility service stays on re-reports nothing — and
    // each report appends an evidence row server-side, so a set is what keeps the record honest.
    private val reportedIntegritySignals = mutableSetOf<ExamIntegritySignal>()

    // [load] and [loadExamSettings] race each other, and monitoring needs both: the attempt to know
    // it's IN_PROGRESS and worth reporting on, the exam to know whether a finding blocks. Starting
    // on whichever lands first would let the very first emission — the runner re-check itself — be
    // judged against a default enforceIntegrity of false and then never fire again.
    private var attemptLoaded = false
    private var examSettingsLoaded = false

    fun start(examId: String, attemptId: String) {
        if (started) return
        started = true
        _uiState.update { it.copy(examId = examId, attemptId = attemptId) }
        load(attemptId)
        loadExamSettings(examId)
    }

    fun retry() {
        // A reset attempt is gone for good — reloading it can only fail the same way (AND-96).
        if (_uiState.value.attemptUnreachable) return
        val attemptId = _uiState.value.attemptId
        if (attemptId.isNotEmpty()) load(attemptId)
    }

    /**
     * Recognises the refusals that mean this attempt can never be written to again, and tears the
     * runner down when one arrives. Returns true when it handled the message, so callers can stop
     * where they are.
     *
     * Every attempt-scoped endpoint answers 404 the moment a committee reset deletes the row
     * (CR-646), and each one of them is polled or retried on its own schedule — so the check belongs
     * at each call site rather than only on the load path, or the runner would keep autosaving,
     * polling and uploading into an attempt that isn't there. CR-705 names the same set for the web
     * client's own autosave loop; [CbtErrors.isAttemptUnreachable] is this app's copy of it.
     */
    private fun handleIfAttemptUnreachable(message: String?): Boolean {
        if (!CbtErrors.isAttemptUnreachable(message)) return false
        onAttemptUnreachable(message.orEmpty())
        return true
    }

    /**
     * Stops everything and hands the student back to the exam page (AND-96).
     *
     * Deliberately not a lock like [blockForIntegrity]: those keep the attempt on screen because it
     * still exists server-side and still needs submitting. Here there is nothing to submit to and
     * nothing to come back to, so the local answers go with the attempt they belonged to — keeping
     * them would only offer to save work into an id that resolves nowhere.
     */
    private fun onAttemptUnreachable(message: String) {
        if (_uiState.value.attemptUnreachable) return
        Log.w(TAG, "Attempt can no longer be reached ($message) — returning to the exam page")

        countdownJob?.cancel()
        micPollJob?.cancel()
        locationReportJob?.cancel()
        integrityJob?.cancel()
        debounceJob?.cancel()
        dirtyQuestionIds.clear()

        val state = _uiState.value
        _uiState.update {
            it.copy(
                attemptUnreachable = true,
                answers = emptyMap(),
                isSaving = false,
                saveError = null,
                isSubmitting = false,
                submitError = null,
            )
        }
        _effect.trySend(
            ExamRunnerEffect.AttemptUnreachable(state.examId, state.displayStatus, message)
        )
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
                                QuestionType.ORDERING ->
                                    AnswerResponse.Ordering(question.orderingItems.map { it.id })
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
                        attemptLoaded = true
                        startIntegrityMonitoring()
                    }

                    is Resource.Error -> {
                        // A reset attempt gets routed out rather than parked on an error state with
                        // a "Coba lagi" that can only 404 again (AND-96).
                        if (handleIfAttemptUnreachable(result.message)) return@collect
                        _uiState.update { it.copy(isLoading = false, error = result.message) }
                    }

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

    /** Loads the two per-exam settings the runner needs but the attempt endpoint doesn't carry:
     *  `cameraMode` (AND-52) and `enforceIntegrity`/`appSwitchLimit` (AND-59). Independent of
     *  [load] — a failure here leaves capture OFF and the lockdown disengaged rather than blocking
     *  the exam (AND-52 DoD: capture failures never block the exam). The lockdown failing open on
     *  a network error is survivable because it was never the real enforcement: the server counts
     *  app switches and locks the attempt whether or not this call landed. */
    private fun loadExamSettings(examId: String) {
        viewModelScope.launch {
            getExamDetail(examId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        result.data?.let { detail ->
                            _uiState.update {
                                it.copy(
                                    cameraMode = detail.cameraMode,
                                    enforceIntegrity = detail.enforceIntegrity,
                                    appSwitchLimit = detail.appSwitchLimit,
                                    displayStatus = detail.displayStatus,
                                )
                            }
                        }
                        examSettingsLoaded = true
                        startIntegrityMonitoring()
                    }

                    // A failed fetch leaves enforceIntegrity at its default false, so monitoring
                    // still runs and still reports — the server no-ops the report when the exam
                    // doesn't enforce integrity anyway — but it won't block. Same fail-open posture
                    // the camera mode and the lockdown already take here.
                    is Resource.Error -> {
                        examSettingsLoaded = true
                        startIntegrityMonitoring()
                    }

                    else -> Unit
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
                    // The poll runs every 5s, so it is usually the first call to learn the attempt
                    // was reset — and the loop below would otherwise keep asking about an id the
                    // server no longer knows (AND-96). Every other failure, a stray 404 included
                    // (AND-133), is logged and skipped: the next tick is 5s away, and the committee
                    // mute state is nothing the student can act on.
                    is Resource.Error -> {
                        if (handleIfAttemptUnreachable(result.message)) break
                        Log.w(TAG, "Microphone state poll failed: ${result.message}")
                    }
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
                    // AND-59: a simulated fix is an integrity failure, not a position worth
                    // reporting — the endpoint takes latitude/longitude and has no field to record
                    // a spoof, so the spoofed position is never sent and the block is client-side.
                    if (location.isMock && _uiState.value.enforceIntegrity) {
                        blockForMockLocation()
                        break
                    }
                    when (val result = reportExamLocation(attemptId, location.latitude, location.longitude)) {
                        is Resource.Error -> {
                            if (handleIfAttemptUnreachable(result.message)) break
                            Log.w(TAG, "Location report failed: ${result.message}")
                        }
                        else -> Unit
                    }
                }
                delay(LOCATION_REPORT_INTERVAL_MS)
            }
        }
    }

    /**
     * Watches the device for the duration of the attempt (AND-64 action 7, AND-65 action 6) and
     * re-checks on entering the runner, so a student who enables USB debugging, turns on a
     * remote-support accessibility service, or plugs in an HDMI cable *after* clearing the start
     * gate doesn't simply keep going.
     *
     * Every finding is reported to the server whether or not it blocks — with `enforceIntegrity`
     * off the endpoint stores nothing and the exam carries on untouched (AND-66 DoD), and the
     * evidence is what the committee reads either way. Blocking is client-side only; see
     * [blockForIntegrity].
     */
    private fun startIntegrityMonitoring() {
        if (integrityJob?.isActive == true) return
        if (!attemptLoaded || !examSettingsLoaded) return
        // A resumed SUBMITTED/GRADED/LOCKED attempt is read-only and already over; there is nothing
        // to block and the violation endpoint would 400 on it anyway.
        if (_uiState.value.isLocked) return

        integrityJob = viewModelScope.launch {
            integrityChecker.observe().collect { findings ->
                if (_uiState.value.isLocked) return@collect
                onIntegrityFindings(findings)
            }
        }
    }

    /** Screen recording, reported by the runner screen — `WindowManager.addScreenRecordingCallback`
     *  needs a window, so it can't live in the Context-backed [DeviceIntegrityChecker] with the
     *  rest of the monitoring (AND-65 action 5, API 35+ only). */
    fun onScreenRecordingDetected() {
        if (_uiState.value.isLocked) return
        onIntegrityFindings(listOf(ExamIntegrityFinding(ExamIntegritySignal.SCREEN_RECORDING)))
    }

    private fun onIntegrityFindings(findings: List<ExamIntegrityFinding>) {
        val attemptId = _uiState.value.attemptId
        if (findings.isEmpty() || attemptId.isEmpty()) return

        findings.filter { reportedIntegritySignals.add(it.signal) }.forEach { finding ->
            viewModelScope.launch {
                // Fire-and-forget with no retry, exactly like ReportAppSwitchUseCase: each call
                // appends an evidence row, so a resent timeout would double-count one violation.
                when (val result = reportIntegrityViolation(attemptId, finding)) {
                    is Resource.Error -> {
                        if (!handleIfAttemptUnreachable(result.message)) {
                            Log.w(TAG, "Integrity violation report failed: ${result.message}")
                        }
                    }
                    else -> Unit
                }
            }
        }

        if (_uiState.value.enforceIntegrity) blockForIntegrity(findings.first())
    }

    /**
     * Stops the attempt where the student sits, on the same terms as [blockForMockLocation] below
     * rather than the app-switch lock above — deliberately, because CR-539 is explicit that the
     * violation endpoint never locks or scores the attempt: these signals are heuristics that can
     * fire on a legitimate device, so the server keeps a record and leaves the status alone. That
     * makes the attempt still open server-side, so "Selesai Ujian" stays available (answering is
     * what's blocked, not handing in) and the countdown keeps running so an abandoned attempt still
     * auto-submits instead of hanging IN_PROGRESS.
     *
     * (AND-65's description asks for AND-51's report-then-lock path and its locked result screen.
     * That predates the contract above; routing there would show a locked result for an attempt the
     * server still considers IN_PROGRESS and strand the student's saved answers unsubmitted.)
     */
    private fun blockForIntegrity(finding: ExamIntegrityFinding) {
        if (_uiState.value.integrityBlock != null) return
        Log.w(TAG, "Integrity violation detected (${finding.signal}) — attempt blocked client-side")
        _uiState.update { it.copy(integrityBlock = finding) }
        _effect.trySend(ExamRunnerEffect.ShowIntegrityBlocked(finding.signal.message))
    }

    /** Stops the attempt where the student sits (AND-59). Deliberately narrower than the app-switch
     *  lock: the server knows nothing about this, so the attempt stays open server-side and
     *  "Selesai Ujian" stays available — answering is what's blocked, not handing in. The countdown
     *  keeps running for the same reason, so an abandoned attempt still auto-submits at the
     *  deadline instead of hanging IN_PROGRESS. */
    private fun blockForMockLocation() {
        if (_uiState.value.isMockLocationBlocked) return
        Log.w(TAG, "Mock location detected — attempt blocked client-side")
        _uiState.update { it.copy(isMockLocationBlocked = true) }
        _effect.trySend(ExamRunnerEffect.ShowIntegrityBlocked(MOCK_LOCATION_MESSAGE))
    }

    /** Reported by the runner screen after `startLockTask()` settles, and again whenever the
     *  student returns — screen pinning can be dropped while they're away, and the on-screen
     *  claim about what's protecting them has to follow reality. */
    fun onLockTierChanged(tier: ExamLockTier) {
        if (_uiState.value.lockTier == tier) return
        _uiState.update { it.copy(lockTier = tier) }
    }

    fun selectAnswer(questionId: String, response: AnswerResponse) {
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

            is Resource.Error -> {
                // Checked before the state update: an attempt that no longer exists must not leave
                // a save error (and its dirty ids) behind for the reschedule to pick up (AND-96).
                if (handleIfAttemptUnreachable(result.message)) return
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = result.message,
                        autosaveBlocked = it.autosaveBlocked || CbtErrors.isAttemptClosed(result.message),
                    )
                }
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
                        integrityJob?.cancel()
                        _uiState.update { it.copy(isSubmitting = false, isSubmitted = true, submitError = null) }
                        _effect.trySend(ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId))
                    }

                    is Resource.Error -> when {
                        // Nothing to reconcile with: the attempt this submit was aimed at is gone,
                        // and so are the answers it held (AND-96). handleIfAttemptGone does the
                        // teardown and routes back to the exam page.
                        handleIfAttemptUnreachable(result.message) -> Unit

                        // Already SUBMITTED/GRADED server-side (a race, or a previous session already
                        // finished it) — the desired end state is already true, so treat it as done.
                        CbtErrors.isAttemptClosed(result.message) -> {
                            countdownJob?.cancel()
                            micPollJob?.cancel()
                            locationReportJob?.cancel()
                            integrityJob?.cancel()
                            _uiState.update {
                                it.copy(isSubmitting = false, isSubmitted = true, submitError = null)
                            }
                            _effect.trySend(ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId))
                        }

                        else -> _uiState.update { it.copy(isSubmitting = false, submitError = result.message) }
                    }

                    else -> Unit
                }
            }
        }
    }

    /** Called when the runner screen detects the app was backgrounded (AND-51) — the exam is only
     *  ever the single foreground destination while an attempt is being sat, so an ON_STOP on its
     *  own lifecycle owner means the student actually left the app, not just navigated in-graph.
     *
     *  With one exception (SG-30): on a large screen Android 16 ignores the manifest's portrait
     *  lock, so a rotation or a window resize recreates the Activity and dispatches the very same
     *  ON_STOP to a student who never left. The screen passes [isChangingConfigurations] — the
     *  platform's own flag around a configuration-driven recreation, false for a home/recents/other
     *  app departure — and a stop that carries it is not a departure and is not reported. It defaults
     *  to false so that a caller that cannot tell still errs towards reporting: a missed real
     *  departure is the worse failure. */
    fun onAppBackgrounded(isChangingConfigurations: Boolean = false) {
        if (isChangingConfigurations) return
        val state = _uiState.value
        if (state.isLoading || state.error != null || state.isLocked || isReportingAppSwitch) return
        // One violation per leave (AND-59) — see [awaitingForeground].
        val now = SystemClock.elapsedRealtime()
        if (awaitingForeground || now - lastAppSwitchReportAtMs < APP_SWITCH_COALESCE_MS) return
        awaitingForeground = true
        lastAppSwitchReportAtMs = now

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
                                integrityJob?.cancel()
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
                    // 404 is the exception among the failures here: it means the attempt was reset
                    // away while the student was out of the app (AND-96), which ends the runner.
                    is Resource.Error -> handleIfAttemptUnreachable(result.message)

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

    /** Counterpart to [onAppBackgrounded]: the student is back on the exam, so the next departure
     *  is a new one and may be reported. Called on every ON_START, including the first. */
    fun onAppForegrounded() {
        awaitingForeground = false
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
                    is Resource.Error -> {
                        if (!handleIfAttemptUnreachable(result.message)) {
                            Log.w(TAG, "Camera frame upload failed: ${result.message}")
                        }
                    }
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
                    is Resource.Error -> {
                        if (!handleIfAttemptUnreachable(result.message)) {
                            Log.w(TAG, "Audio chunk upload failed: ${result.message}")
                        }
                    }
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

        /** Two reports this close together are one leave dispatched twice, not two departures.
         *  Short enough that a student genuinely leaving twice in a row is still caught the second
         *  time, and erring towards under-reporting is the right way to err with a counter that
         *  locks someone out of their exam. */
        const val APP_SWITCH_COALESCE_MS = 1500L

        const val MOCK_LOCATION_MESSAGE =
            "Lokasi palsu terdeteksi. Ujian dihentikan — matikan aplikasi lokasi palsu, lalu hubungi pengawas."
    }
}
