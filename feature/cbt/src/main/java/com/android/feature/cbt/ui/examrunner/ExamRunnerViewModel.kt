package com.android.feature.cbt.ui.examrunner

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.assessment.integrity.AppLeaveReportGate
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

    fun onAppBackgrounded() {
        isInForeground = false
        val state = _uiState.value
        if (state.isLoading || state.error != null || state.isLocked || leavingScreen || isReportingAppSwitch) return
        if (!appLeaveGate.tryOpen()) return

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
                if (isInForeground) requestLockTask()
            }
        }
    }

    // Backing out lifts the lockdown and nothing watches the app from the exam page, so it is a leave like
    // any other (SG-273), and the runner goes only once the report is in.
    fun leave() {
        val state = _uiState.value
        if (!state.integrityActive) {
            leaveScreen()
            return
        }
        if (isReportingAppSwitch) return

        isReportingAppSwitch = true
        _uiState.update { it.copy(isLeaving = true) }
        viewModelScope.launch {
            try {
                when (val result = reportAppSwitch(state.attemptId)) {
                    is Resource.Success -> {
                        val data = result.data
                        if (data != null) _uiState.update { it.copy(appSwitchCount = data.appSwitchCount) }
                        if (data?.locked == true) lockOutOnAppSwitch(state) else leaveScreen()
                    }

                    // Leaving unreported would make airplane mode a free way out.
                    is Resource.Error -> if (!handleIfAttemptUnreachable(result.message)) {
                        _effect.trySend(
                            ExamRunnerEffect.ShowLeaveFailed(
                                "Gagal keluar dari ujian. Periksa koneksi internet lalu coba lagi.",
                            ),
                        )
                    }

                    else -> Unit
                }
            } finally {
                isReportingAppSwitch = false
                _uiState.update { it.copy(isLeaving = false) }
            }
        }
    }

    private fun leaveScreen() {
        leavingScreen = true
        _effect.trySend(ExamRunnerEffect.Leave)
    }

    private fun lockOutOnAppSwitch(state: ExamRunnerUiState) {
        countdownJob?.cancel()
        micPollJob?.cancel()
        locationReportJob?.cancel()
        integrityJob?.cancel()
        _uiState.update { it.copy(isAppSwitchLocked = true) }
        _effect.trySend(ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId, locked = true))
    }

    fun onAppForegrounded() {
        isInForeground = true
        appLeaveGate.onReturn()
        if (!isReportingAppSwitch) requestLockTask()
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
