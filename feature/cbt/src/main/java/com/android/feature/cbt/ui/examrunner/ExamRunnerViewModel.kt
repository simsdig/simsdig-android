package com.android.feature.cbt.ui.examrunner

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.assessment.integrity.BackOutCost
import com.android.core.assessment.integrity.LeaveReporter
import com.android.core.common.Resource
import com.android.core.common.time.ServerClock
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.model.ExamAppSwitchResult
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId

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
    private val serverClock: ServerClock,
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

    private val saveMutex = Mutex()

    private val leaveReporter = LeaveReporter(
        scope = viewModelScope,
        noun = "ujian",
        host = object : LeaveReporter.Host {
            // Every leave of a live attempt is reported, whatever enforceIntegrity says: the exam detail may
            // have failed to load, and the server alone decides whether the leave counts.
            override val reportsLeaves get() = _uiState.value.isLive
            override val backOutCounts get() = _uiState.value.integrityActive
            override val isSubmitting get() = _uiState.value.isSubmitting
            override val appSwitchCount get() = _uiState.value.appSwitchCount
            override val backOutCost get() = _uiState.value.backOutCost
            override suspend fun sendReport(reportId: String) = reportAppSwitch(_uiState.value.attemptId, reportId)
            override fun onCountChanged(count: Int) = _uiState.update { it.copy(appSwitchCount = count) }
            override fun onLocked() = lockOutOnAppSwitch()
            override fun onReportFailed(error: Resource.Error<ExamAppSwitchResult>) =
                handleIfAttemptUnreachable(error.message)
            override fun showWarning(message: String) {
                _effect.trySend(ExamRunnerEffect.ShowAppSwitchWarning(message))
            }
            override fun showLeaveFailed(message: String) {
                _effect.trySend(ExamRunnerEffect.ShowLeaveFailed(message))
            }
            override fun onLeavingChanged(confirmedCost: BackOutCost?) =
                _uiState.update { it.copy(leavingCost = confirmedCost) }
            override fun confirmLeaveAgain() {
                _effect.trySend(ExamRunnerEffect.ConfirmLeave)
            }
            override fun leaveScreen() {
                _effect.trySend(ExamRunnerEffect.Leave)
            }
            override fun requestLockTask() = this@ExamRunnerViewModel.requestLockTask()
        },
    )

    private var micPollJob: Job? = null
    private var isUploadingCameraFrame = false
    private var isUploadingAudioChunk = false

    private var locationReportJob: Job? = null

    private var integrityJob: Job? = null

    /** Keyed with the detail, so a debugging setting switched on after another is still reported. */
    private val reportedIntegritySignals = mutableSetOf<Pair<ExamIntegritySignal, String?>>()

    /** The observer's last reading, judged again when the student returns: a block only lifts in front of them. */
    private var latestIntegrityFindings: List<ExamIntegrityFinding> = emptyList()
    private var isInForeground = true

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
                val now = LocalDateTime.ofInstant(serverClock.now(), ZoneId.systemDefault())
                val remaining = Duration.between(now, deadline).seconds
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
                    is Resource.Success -> {
                        _uiState.update { it.copy(micUnmuted = result.data ?: false) }
                        leaveReporter.resendUnsentLeaves()
                    }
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
                latestIntegrityFindings = findings
                // Locked, the observer only watches for a liftable block's cause to go away.
                if (_uiState.value.isLocked && !liftIntegrityBlockIfCleared(findings)) return@collect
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

        findings.filter { reportedIntegritySignals.add(it.signal to it.detail) }.forEach { finding ->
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

        val blocking = findings.firstOrNull { it.blocking } ?: return
        if (_uiState.value.enforceIntegrity) blockForIntegrity(blocking)
    }

    private fun blockForIntegrity(finding: ExamIntegrityFinding) {
        if (_uiState.value.integrityBlock != null) return
        Log.w(TAG, "Integrity violation detected (${finding.signal}) — attempt blocked client-side")
        _uiState.update { it.copy(integrityBlock = finding) }
        _effect.trySend(ExamRunnerEffect.ShowIntegrityBlocked(finding.message))
    }

    /**
     * Lifts a block whose cause is gone (SG-460), once nothing else would block and the student is back in the
     * exam. Lifting while they are still in Settings would make the attempt live again with the leave already
     * missed, since it was not reported while blocked. Returns true when the attempt is live again.
     */
    private fun liftIntegrityBlockIfCleared(findings: List<ExamIntegrityFinding>): Boolean {
        val block = _uiState.value.integrityBlock ?: return false
        if (!block.liftsByItself || !isInForeground) return false
        if (findings.any { it.blocking }) return false

        Log.i(TAG, "Integrity violation cleared (${block.signal}) — attempt unblocked client-side")
        // Forgotten so that switching it on again is evidence again.
        reportedIntegritySignals.remove(block.signal to block.detail)
        _uiState.update { it.copy(integrityBlock = null) }
        if (_uiState.value.isLocked) return false
        _effect.trySend(ExamRunnerEffect.ShowIntegrityCleared(INTEGRITY_CLEARED_MESSAGE))
        val attemptId = _uiState.value.attemptId
        startMicPolling(attemptId)
        startLocationReporting(attemptId)
        return true
    }

    private fun blockForMockLocation() {
        if (_uiState.value.isMockLocationBlocked) return
        Log.w(TAG, "Mock location detected — attempt blocked client-side")
        _uiState.update { it.copy(isMockLocationBlocked = true) }
        _effect.trySend(ExamRunnerEffect.ShowIntegrityBlocked(MOCK_LOCATION_MESSAGE))
    }

    /** Re-reported when the student returns: pinning can be dropped while they are away. */
    fun onLockTierChanged(tier: ExamLockTier) {
        val previous = _uiState.value.lockTier
        if (previous == tier) return
        val held = tier != ExamLockTier.NONE
        // A device that has pinned once can pin again, so a waiver given before does not outlive it.
        _uiState.update {
            it.copy(lockTier = tier, pinEverHeld = it.pinEverHeld || held, pinWaived = it.pinWaived && !held)
        }
        if (!held && _uiState.value.integrityActive) {
            _effect.trySend(ExamRunnerEffect.ShowUnpinnedWarning(UNPINNED_MESSAGE))
        }
    }

    fun requestPin() {
        if (!_uiState.value.needsPin) return
        _uiState.update { it.copy(pinAttempts = it.pinAttempts + 1, lockTaskRequest = it.lockTaskRequest + 1) }
    }

    fun continueWithoutPin() {
        val state = _uiState.value
        if (!state.needsPin || !state.canWaivePin) return
        _uiState.update { it.copy(pinWaived = true) }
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

    private suspend fun saveDirtyAnswersNow() = saveMutex.withLock { saveDirtyAnswersLocked() }

    private suspend fun saveDirtyAnswersLocked() {
        if (dirtyQuestionIds.isEmpty()) return
        val state = _uiState.value
        if (state.autosaveBlocked) return

        val idsToSave = dirtyQuestionIds.toSet()
        val payload = idsToSave.associateWith { state.answers.getValue(it) }

        _uiState.update { it.copy(isSaving = true) }
        when (val result = saveExamAnswers(state.attemptId, payload)) {
            is Resource.Success -> {
                _uiState.update { current ->
                    dirtyQuestionIds -= idsToSave.filter { current.answers[it] == payload[it] }.toSet()
                    current.copy(isSaving = false, saveError = null)
                }
                leaveReporter.resendUnsentLeaves()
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

            if (dirtyQuestionIds.isNotEmpty() && !_uiState.value.autosaveBlocked) {
                _uiState.update { it.copy(isSubmitting = false, submitError = UNSAVED_ANSWERS_MESSAGE) }
                scheduleAutosave()
                return@launch
            }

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

    fun leave() = leaveReporter.leave()

    fun onAppBackgrounded() {
        isInForeground = false
        leaveReporter.onAppBackgrounded()
    }

    fun onAppForegrounded() {
        isInForeground = true
        leaveReporter.onAppForegrounded()
        if (_uiState.value.integrityBlock != null && liftIntegrityBlockIfCleared(latestIntegrityFindings)) {
            onIntegrityFindings(latestIntegrityFindings)
        }
    }

    private fun lockOutOnAppSwitch() {
        val state = _uiState.value
        countdownJob?.cancel()
        micPollJob?.cancel()
        locationReportJob?.cancel()
        integrityJob?.cancel()
        _uiState.update { it.copy(isAppSwitchLocked = true) }
        _effect.trySend(ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId, locked = true))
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

        const val UNSAVED_ANSWERS_MESSAGE =
            "Ada jawaban yang belum tersimpan. Periksa koneksi internet, lalu coba lagi."

        const val INTEGRITY_CLEARED_MESSAGE = "Pengaturan sudah aman. Ujian bisa dilanjutkan."

        const val MOCK_LOCATION_MESSAGE =
            "Lokasi palsu terdeteksi. Ujian dihentikan — matikan aplikasi lokasi palsu, lalu hubungi pengawas."

        const val UNPINNED_MESSAGE = "Sematan aplikasi dilepas. Sematkan kembali untuk melanjutkan ujian."
    }
}
