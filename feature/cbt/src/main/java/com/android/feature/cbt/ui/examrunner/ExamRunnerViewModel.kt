package com.android.feature.cbt.ui.examrunner

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.assessment.integrity.AppLeaveReportGate
import com.android.core.assessment.integrity.backOutFailedMessage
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

    private val _effect = Channel<ExamRunnerEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var started = false
    private var countdownJob: Job? = null

    private val dirtyQuestionIds = mutableSetOf<String>()
    private var debounceJob: Job? = null
    private var isAutosaving = false

    private var isReportingAppSwitch = false

    // A confirmed back-out's own report (SG-273). A leave of the app while it is in flight is held in
    // [missedLeave] and reported if the back-out fails, and a back-out confirmed while a leave is
    // being reported waits for it in [leaveAfterReport].
    private var isReportingBackOut = false
    private var missedLeave = false
    private var leaveAfterReport = false

    private val appLeaveGate = AppLeaveReportGate()

    private var isInForeground = true

    // Popping the runner dispatches ON_STOP, which is not a leave of the app.
    private var leavingScreen = false

    private var micPollJob: Job? = null
    private var isUploadingCameraFrame = false
    private var isUploadingAudioChunk = false

    private var locationReportJob: Job? = null

    private var integrityJob: Job? = null

    private val reportedIntegritySignals = mutableSetOf<ExamIntegritySignal>()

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
        if (_uiState.value.attemptUnreachable) return
        val attemptId = _uiState.value.attemptId
        if (attemptId.isNotEmpty()) load(attemptId)
    }

    private fun handleIfAttemptUnreachable(message: String?): Boolean {
        if (!CbtErrors.isAttemptUnreachable(message)) return false
        onAttemptUnreachable(message.orEmpty())
        return true
    }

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
                        // Poll only once the true status is known; a resumed locked attempt must not poll.
                        startMicPolling(attemptId)
                        startLocationReporting(attemptId)
                        attemptLoaded = true
                        startIntegrityMonitoring()
                    }

                    is Resource.Error -> {
                        if (handleIfAttemptUnreachable(result.message)) return@collect
                        _uiState.update { it.copy(isLoading = false, error = result.message) }
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun startCountdown(deadline: LocalDateTime?) {
        countdownJob?.cancel()
        if (deadline == null) return

        countdownJob = viewModelScope.launch {
            while (isActive) {
                val remaining = Duration.between(LocalDateTime.now(), deadline).seconds
                if (remaining <= 0) {
                    _uiState.update { it.copy(remainingSeconds = 0, isTimeUp = true) }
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

    /** Fails open: the server counts app switches and locks the attempt whether or not this call landed. */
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

                    // Fail-open: enforceIntegrity stays false, monitoring still reports.
                    is Resource.Error -> {
                        examSettingsLoaded = true
                        startIntegrityMonitoring()
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun startMicPolling(attemptId: String) {
        micPollJob?.cancel()
        micPollJob = viewModelScope.launch {
            while (isActive) {
                if (_uiState.value.isLocked) break
                when (val result = getMicrophoneState(attemptId)) {
                    is Resource.Success -> _uiState.update { it.copy(micUnmuted = result.data ?: false) }
                    // Only a vanished attempt (AND-96) stops the poll; any other failure, a stray 404 included (AND-133), is skipped.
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

    /** A failed fix or report just skips that tick; never surfaced to the student. */
    private fun startLocationReporting(attemptId: String) {
        locationReportJob?.cancel()
        locationReportJob = viewModelScope.launch {
            while (isActive) {
                if (_uiState.value.isLocked) break
                val location = locationService.getCurrentLocation()
                if (location != null) {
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

    private fun startIntegrityMonitoring() {
        if (integrityJob?.isActive == true) return
        if (!attemptLoaded || !examSettingsLoaded) return
        if (_uiState.value.isLocked) return

        integrityJob = viewModelScope.launch {
            integrityChecker.observe().collect { findings ->
                if (_uiState.value.isLocked) return@collect
                onIntegrityFindings(findings)
            }
        }
    }

    fun onScreenRecordingDetected() {
        if (_uiState.value.isLocked) return
        onIntegrityFindings(listOf(ExamIntegrityFinding(ExamIntegritySignal.SCREEN_RECORDING)))
    }

    private fun onIntegrityFindings(findings: List<ExamIntegrityFinding>) {
        val attemptId = _uiState.value.attemptId
        if (findings.isEmpty() || attemptId.isEmpty()) return

        findings.filter { reportedIntegritySignals.add(it.signal) }.forEach { finding ->
            viewModelScope.launch {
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

    private fun blockForIntegrity(finding: ExamIntegrityFinding) {
        if (_uiState.value.integrityBlock != null) return
        Log.w(TAG, "Integrity violation detected (${finding.signal}) — attempt blocked client-side")
        _uiState.update { it.copy(integrityBlock = finding) }
        _effect.trySend(ExamRunnerEffect.ShowIntegrityBlocked(finding.signal.message))
    }

    private fun blockForMockLocation() {
        if (_uiState.value.isMockLocationBlocked) return
        Log.w(TAG, "Mock location detected — attempt blocked client-side")
        _uiState.update { it.copy(isMockLocationBlocked = true) }
        _effect.trySend(ExamRunnerEffect.ShowIntegrityBlocked(MOCK_LOCATION_MESSAGE))
    }

    /** Re-reported when the student returns: pinning can be dropped while they are away. */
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

    private fun runAutosaveCycle() {
        if (isAutosaving) return
        viewModelScope.launch {
            isAutosaving = true
            try {
                saveDirtyAnswersNow()
            } finally {
                isAutosaving = false
            }
            if (dirtyQuestionIds.isNotEmpty() && !_uiState.value.autosaveBlocked) {
                scheduleAutosave()
            }
        }
    }

    private suspend fun saveDirtyAnswersNow() {
        if (dirtyQuestionIds.isEmpty()) return
        val state = _uiState.value
        if (state.autosaveBlocked) return

        val idsToSave = dirtyQuestionIds.toSet()
        val payload = idsToSave.associateWith { state.answers.getValue(it) }

        _uiState.update { it.copy(isSaving = true) }
        when (val result = saveExamAnswers(state.attemptId, payload)) {
            is Resource.Success -> _uiState.update { current ->
                dirtyQuestionIds -= idsToSave.filter { current.answers[it] == payload[it] }.toSet()
                current.copy(isSaving = false, saveError = null)
            }

            is Resource.Error -> {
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

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting || state.isSubmitted) return
        debounceJob?.cancel()
        _uiState.update { it.copy(isSubmitting = true, submitError = null) }

        viewModelScope.launch {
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
                        handleIfAttemptUnreachable(result.message) -> Unit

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

    // Every leave of a live attempt is reported, whatever enforceIntegrity says: the exam detail may
    // have failed to load, and the server alone decides whether the leave counts.
    fun onAppBackgrounded() {
        isInForeground = false
        val state = _uiState.value
        if (!state.isLive || leavingScreen) return
        if (isReportingBackOut) {
            missedLeave = true
            return
        }
        if (isReportingAppSwitch || !appLeaveGate.tryOpen()) return
        reportLeave(state)
    }

    private fun reportLeave(state: ExamRunnerUiState) {
        isReportingAppSwitch = true
        viewModelScope.launch {
            try {
                when (val result = reportAppSwitch(state.attemptId)) {
                    is Resource.Success -> {
                        val data = result.data ?: return@launch
                        val previousCount = _uiState.value.appSwitchCount
                        _uiState.update { it.copy(appSwitchCount = data.appSwitchCount) }

                        when {
                            data.locked -> lockOutOnAppSwitch(state)
                            data.appSwitchCount != previousCount -> {
                                val message = if (data.remainingWarnings > 0) {
                                    "Pelanggaran terdeteksi! Sisa peringatan: ${data.remainingWarnings}."
                                } else {
                                    "Pelanggaran terakhir! Ujian otomatis terkunci jika terulang."
                                }
                                _effect.trySend(ExamRunnerEffect.ShowAppSwitchWarning(message))
                            }
                        }
                    }
                    is Resource.Error -> handleIfAttemptUnreachable(result.message)

                    else -> Unit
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

    // The runner goes only once the back-out is reported; see [BackOutCost] for why it counts. Reported
    // on every live attempt, as [onAppBackgrounded] is, but only an integrity exam keeps the student here
    // when the report cannot be sent.
    fun leave() {
        val state = _uiState.value
        // Popping cancels a submit in flight.
        if (state.isSubmitting || isReportingBackOut || leaveAfterReport) return
        if (!state.isLive) {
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
                            lockOutOnAppSwitch(state)
                        } else {
                            left = true
                        }
                    }

                    // Any refusal (closed attempt, dead session) is not the student's doing.
                    is Resource.Error -> when {
                        handleIfAttemptUnreachable(result.message) -> Unit
                        result.isOffline && state.integrityActive -> _effect.trySend(
                            ExamRunnerEffect.ShowLeaveFailed(backOutFailedMessage("ujian")),
                        )
                        else -> left = true
                    }

                    else -> left = true
                }
            } finally {
                isReportingBackOut = false
                if (left) leaveScreen() else stayAfterBackOut()
            }
        }
    }

    private fun stayAfterBackOut() {
        _uiState.update { it.copy(isLeaving = false) }
        val state = _uiState.value
        when {
            !state.isLive -> Unit
            missedLeave -> {
                missedLeave = false
                reportLeave(state)
            }
            isInForeground -> requestLockTask()
        }
    }

    // isLeaving stays set so the dialog holds its text until the runner is gone.
    private fun leaveScreen() {
        leavingScreen = true
        _effect.trySend(ExamRunnerEffect.Leave)
    }

    // A lock or an unreachable attempt in the meantime has already routed the student away.
    private fun resumeLeave() {
        leaveAfterReport = false
        _uiState.update { it.copy(isLeaving = false) }
        val state = _uiState.value
        if (!state.isAppSwitchLocked && !state.attemptUnreachable) leave()
    }

    private fun lockOutOnAppSwitch(state: ExamRunnerUiState) {
        countdownJob?.cancel()
        micPollJob?.cancel()
        locationReportJob?.cancel()
        integrityJob?.cancel()
        _uiState.update { it.copy(isAppSwitchLocked = true) }
        _effect.trySend(ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId, locked = true))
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

    /** Fire-and-forget: a failure here must never interrupt the exam. */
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

        const val MOCK_LOCATION_MESSAGE =
            "Lokasi palsu terdeteksi. Ujian dihentikan — matikan aplikasi lokasi palsu, lalu hubungi pengawas."
    }
}
