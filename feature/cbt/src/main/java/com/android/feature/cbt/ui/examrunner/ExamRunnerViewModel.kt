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
import com.android.core.question.model.pickLimitRefusalMessage
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.domain.usecase.ReportAppSwitchUseCase
import com.android.feature.cbt.domain.usecase.ReportExamLocationUseCase
import com.android.feature.cbt.domain.usecase.ReportIntegrityViolationUseCase
import com.android.feature.cbt.domain.usecase.SaveExamAnswersUseCase
import com.android.feature.cbt.domain.usecase.SubmitExamAttemptUseCase
import com.android.feature.cbt.util.DeviceIntegrityChecker
import com.android.core.assessment.location.LocationService
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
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
            override val attemptOver get() = _uiState.value.isOver
            override val backOutCounts get() = _uiState.value.integrityActive
            // Leaving between two tries after the end would stop the hand-in just the same.
            override val isSubmitting get() = _uiState.value.let { it.isSubmitting || it.isHandInPending }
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

    private var locationReportJob: Job? = null

    private var integrityJob: Job? = null

    /** Keyed with the detail, so a debugging setting switched on after another is still reported. */
    private val reportedIntegritySignals = mutableSetOf<Pair<ExamIntegritySignal, String?>>()

    /** The observer's last reading, judged again when the student returns: a block only lifts in front of them. */
    private var latestIntegrityFindings: List<ExamIntegrityFinding> = emptyList()
    private var isInForeground = true

    private var pinHeldInForeground = false
    private var pausedWithoutPin = false

    // A second tap on Keluar would pop the page behind this one too.
    private var leftPending = false

    private var attemptLoaded = false

    /** From the exam's `requireLocation`; true while unknown (SG-502). */
    private var reportsLocation = false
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

        stopLiveJobs()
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
                                refusedQuestionIds = emptySet(),
                                currentIndex = 0,
                                deadline = attempt.deadline,
                                isReadOnly = attempt.status != ExamAttemptStatus.IN_PROGRESS,
                                appSwitchCount = attempt.appSwitchCount,
                                isAppSwitchLocked = attempt.status == ExamAttemptStatus.LOCKED,
                            )
                        }
                        startCountdown(attempt.deadline)
                        // The resend tick ends while the attempt reloads, so a leave left unsent goes now (SG-480).
                        leaveReporter.resendUnsentLeaves()
                        attemptLoaded = true
                        // Started only once the true status is known; a resumed locked attempt must not report.
                        startLocationReporting(attemptId)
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
                    _uiState.update { it.copy(remainingSeconds = 0, isTimeUp = true, submitError = null) }
                    handInUntilOver()
                    break
                }
                _uiState.update {
                    it.copy(remainingSeconds = remaining, totalSeconds = it.totalSeconds ?: remaining)
                }
                delay(1000)
            }
        }
    }

    private suspend fun handInUntilOver() {
        for (wait in generateSequence(HAND_IN_FIRST_WAIT_MS) { minOf(it * 2, HAND_IN_LONGEST_WAIT_MS) }) {
            submit()
            delay(wait)
            // A dead connection can take minutes to fail. The try goes on, but the page says so by now.
            _uiState.update { it.copy(isHandInSlow = true) }
            _uiState.first { !it.isSubmitting }
            if (_uiState.value.isOver) return
        }
    }

    /** Fails open: the server counts app switches and locks the attempt whether or not this call landed. */
    private fun loadExamSettings(examId: String) {
        viewModelScope.launch {
            getExamDetail(examId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        // Unknown settings report anyway: Core drops a report for an exam without location.
                        reportsLocation = result.data?.requireLocation ?: true
                        result.data?.let { detail ->
                            _uiState.update {
                                it.copy(
                                    enforceIntegrity = detail.enforceIntegrity,
                                    appSwitchLimit = detail.appSwitchLimit,
                                    displayStatus = detail.displayStatus,
                                )
                            }
                        }
                        examSettingsLoaded = true
                        startLocationReporting(_uiState.value.attemptId)
                        startIntegrityMonitoring()
                    }

                    // Fail-open: enforceIntegrity stays false, monitoring and the location report still run.
                    is Resource.Error -> {
                        reportsLocation = true
                        examSettingsLoaded = true
                        startLocationReporting(_uiState.value.attemptId)
                        startIntegrityMonitoring()
                    }

                    else -> Unit
                }
            }
        }
    }

    /**
     * A failed fix or report just skips that tick; never surfaced to the student. Waits for both the attempt
     * and the exam settings, since only an exam with `requireLocation` on may report (SG-502).
     */
    private fun startLocationReporting(attemptId: String, restart: Boolean = false) {
        if (!attemptLoaded || !examSettingsLoaded || !reportsLocation) return
        // A repeated load keeps the running loop; a lifted block restarts it so the position goes now.
        if (restart) locationReportJob?.cancel() else if (locationReportJob?.isActive == true) return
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
        // A leave left unsent stopped being resent at the block.
        leaveReporter.resendUnsentLeaves()
        startLocationReporting(_uiState.value.attemptId, restart = true)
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
        val held = tier != ExamLockTier.NONE
        // Checked on every reading: a pin kept through a screen-off reads the same on return.
        if (held && isInForeground && _uiState.value.integrityActive && !pinHeldInForeground) {
            pinHeldInForeground = true
            leaveReporter.onBackInFront()
        }
        val previous = _uiState.value.lockTier
        if (previous == tier) return
        // A device that has pinned once can pin again, so a waiver given before does not outlive it.
        _uiState.update {
            it.copy(lockTier = tier, pinEverHeld = it.pinEverHeld || held, pinWaived = it.pinWaived && !held)
        }
        if (held || !_uiState.value.integrityActive) return
        _effect.trySend(ExamRunnerEffect.ShowUnpinnedWarning(UNPINNED_MESSAGE))
        if (isInForeground && pinHeldInForeground) {
            pinHeldInForeground = false
            leaveReporter.onLeftInFront()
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
                val refused = result.data.orEmpty() intersect idsToSave
                val updated = _uiState.updateAndGet { current ->
                    // A refused answer leaves the queue too: resending it unchanged is refused every time.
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
                        _effect.trySend(ExamRunnerEffect.ShowAnswersRefused(it))
                    }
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
        // After the end the reason stays on the page while the next try runs.
        _uiState.update { it.copy(isSubmitting = true, submitError = it.submitError.takeIf { state.isTimeUp }) }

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

                    is Resource.Success -> onSubmitted(state.examId, state.attemptId)

                    is Resource.Error -> when {
                        handleIfAttemptUnreachable(result.message) -> Unit

                        CbtErrors.isAttemptClosed(result.message) -> onSubmitted(state.examId, state.attemptId)

                        else -> _uiState.update { it.copy(isSubmitting = false, submitError = result.message) }
                    }

                    else -> Unit
                }
            }
        }
    }

    fun leave() {
        if (!_uiState.value.isHandInPending) return leaveReporter.leave()
        if (leftPending) return
        leftPending = true
        _effect.trySend(ExamRunnerEffect.Leave)
    }

    fun onAppBackgrounded() {
        isInForeground = false
        pinHeldInForeground = false
        leaveReporter.onAppBackgrounded()
    }

    // Waived through unpinned, the questions stay on screen under another app's overlay (SG-514).
    fun onAppPaused() {
        val state = _uiState.value
        if (!isInForeground || !state.integrityActive || !state.pinWaived || state.lockTier != ExamLockTier.NONE) return
        pausedWithoutPin = true
        leaveReporter.onLeftInFront()
    }

    fun onAppResumed() {
        if (!pausedWithoutPin) return
        pausedWithoutPin = false
        leaveReporter.onBackInFront()
    }

    fun onAppForegrounded() {
        isInForeground = true
        leaveReporter.onAppForegrounded()
        if (_uiState.value.isHandInPending) submit()
        if (_uiState.value.integrityBlock != null && liftIntegrityBlockIfCleared(latestIntegrityFindings)) {
            onIntegrityFindings(latestIntegrityFindings)
        }
    }

    // Also reached when Core refuses the submit as already closed: the attempt is handed in either way.
    private fun onSubmitted(examId: String, attemptId: String) {
        stopLiveJobs()
        if (_uiState.value.isTimeUp && dirtyQuestionIds.isNotEmpty()) {
            _effect.trySend(ExamRunnerEffect.ShowAnswersRefused(lateAnswersMessage(dirtyQuestionIds.size)))
        }
        _uiState.update { it.copy(isSubmitting = false, isSubmitted = true, submitError = null) }
        _effect.trySend(ExamRunnerEffect.NavigateToProof(examId, attemptId))
    }

    private fun stopLiveJobs() {
        countdownJob?.cancel()
        locationReportJob?.cancel()
        integrityJob?.cancel()
    }

    private fun lockOutOnAppSwitch() {
        val state = _uiState.value
        stopLiveJobs()
        _uiState.update { it.copy(isAppSwitchLocked = true) }
        _effect.trySend(ExamRunnerEffect.NavigateToResult(state.examId, state.attemptId, locked = true))
    }

    private fun requestLockTask() {
        if (!_uiState.value.integrityActive) return
        _uiState.update { it.copy(lockTaskRequest = it.lockTaskRequest + 1) }
    }

    private companion object {
        const val TAG = "ExamRunnerViewModel"
        const val AUTOSAVE_DEBOUNCE_MS = 800L
        const val LOCATION_REPORT_INTERVAL_MS = 5 * 60 * 1000L
        const val HAND_IN_FIRST_WAIT_MS = 5_000L
        const val HAND_IN_LONGEST_WAIT_MS = 30_000L

        const val UNSAVED_ANSWERS_MESSAGE =
            "Ada jawaban yang belum tersimpan. Periksa koneksi internet, lalu coba lagi."

        fun lateAnswersMessage(count: Int) =
            "$count jawaban terakhir mungkin tidak ikut terkumpul karena waktu ujian sudah habis."

        const val INTEGRITY_CLEARED_MESSAGE = "Pengaturan sudah aman. Ujian bisa dilanjutkan."

        const val MOCK_LOCATION_MESSAGE =
            "Lokasi palsu terdeteksi. Ujian dihentikan — matikan aplikasi lokasi palsu, lalu hubungi pengawas."

        const val UNPINNED_MESSAGE = "Sematan aplikasi dilepas. Sematkan kembali untuk melanjutkan ujian."
    }
}
