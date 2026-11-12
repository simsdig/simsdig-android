package com.android.feature.cbt.ui.examdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.data.local.CbtDevicePreferences
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.domain.usecase.StartExamAttemptUseCase
import com.android.feature.cbt.util.ExamStartIntegrityGate
import com.android.feature.cbt.util.LocationService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExamDetailViewModel(
    private val getExamDetail: GetExamDetailUseCase,
    private val startExamAttempt: StartExamAttemptUseCase,
    private val devicePreferences: CbtDevicePreferences,
    private val locationService: LocationService,
    private val integrityGate: ExamStartIntegrityGate,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ExamDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var examId: String = ""
    private var started = false

    fun start(
        examId: String,
        displayStatus: ExamDisplayStatus,
        attemptStatus: ExamAttemptStatus?,
        attemptId: String?,
    ) {
        if (started) return
        started = true
        this.examId = examId
        _uiState.update {
            it.copy(displayStatus = displayStatus, attemptStatus = attemptStatus, attemptId = attemptId)
        }
        load()
    }

    fun retry() = load()

    fun refresh() = load(refreshing = true)

    private fun load(refreshing: Boolean = false) {
        viewModelScope.launch {
            getExamDetail(examId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(isLoading = !refreshing, refreshing = refreshing, error = null)
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            refreshing = false,
                            exam = result.data,
                            displayStatus = result.data?.displayStatus ?: it.displayStatus,
                            error = null,
                        )
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            refreshing = false,
                            error = if (it.exam == null) result.message else it.error,
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    fun onPrimaryAction() {
        val state = _uiState.value
        when (val action = state.primaryAction) {
            ExamDetailAction.START, ExamDetailAction.RESUME -> {
                val resume = action == ExamDetailAction.RESUME
                // Core checks the code on every start call, and a resume is one (SG-480).
                if (state.exam?.requiresPasscode == true) askForPasscode(resume) else beginStart(resume)
            }
            ExamDetailAction.VIEW_RESULT -> _effect.trySend(
                ExamDetailEffect.NavigateToResult(
                    examId = examId,
                    attemptId = state.attemptId.orEmpty(),
                    locked = state.attemptStatus == ExamAttemptStatus.LOCKED,
                )
            )
            null -> Unit
        }
    }

    /** The check runs again first; a passcode exam goes on to the code screen only once it passes. */
    fun recheckIntegrity() {
        when (_uiState.value.primaryAction) {
            ExamDetailAction.START -> beginStart(resume = false)
            ExamDetailAction.RESUME -> beginStart(resume = true)
            else -> Unit
        }
    }

    private fun askForPasscode(resume: Boolean) {
        val exam = _uiState.value.exam ?: return
        _effect.trySend(
            ExamDetailEffect.NavigateToPasscode(
                examId = examId,
                requireLocation = exam.requireLocation,
                enforceIntegrity = exam.enforceIntegrity,
                resume = resume,
            )
        )
    }

    private fun beginStart(resume: Boolean) {
        if (_uiState.value.starting) return
        _uiState.update {
            it.copy(
                starting = true,
                startError = null,
                integrityRecheckable = false,
                integrityOpensDeveloperOptions = false,
            )
        }

        viewModelScope.launch {
            // Before the location fix, so a phone that cannot save the id is told without a GPS wait.
            val deviceId = devicePreferences.getOrCreateDeviceId() ?: run {
                _uiState.update { it.copy(starting = false, startError = CbtErrors.DEVICE_ID_UNAVAILABLE) }
                return@launch
            }
            val exam = _uiState.value.exam
            // A passcode exam starts from the code screen, which takes its own fix.
            val location = if (exam?.requireLocation == true && !exam.requiresPasscode) {
                locationService.getCurrentLocation(LocationService.START_TIMEOUT_MS)
            } else {
                null
            }
            attemptStart(
                resume = resume,
                deviceId = deviceId,
                latitude = location?.latitude,
                longitude = location?.longitude,
            )
        }
    }

    private suspend fun attemptStart(
        resume: Boolean,
        deviceId: String,
        latitude: Double?,
        longitude: Double?,
    ) {
        val enforceIntegrity = _uiState.value.exam?.enforceIntegrity == true

        when (val clearance = integrityGate.clear(examId, deviceId, enforceIntegrity)) {
            is ExamStartIntegrityGate.Clearance.Blocked -> _uiState.update {
                it.copy(
                    starting = false,
                    startError = clearance.findings.joinToString("\n\n") { finding -> finding.message },
                    integrityRecheckable = clearance.findings.all { finding -> finding.recoverable },
                    integrityOpensDeveloperOptions = clearance.findings.any { finding -> finding.opensDeveloperOptions },
                )
            }

            is ExamStartIntegrityGate.Clearance.Cleared -> if (_uiState.value.exam?.requiresPasscode == true) {
                _uiState.update { it.copy(starting = false) }
                askForPasscode(resume)
            } else {
                sendStart(
                    resume = resume,
                    deviceId = deviceId,
                    latitude = latitude,
                    longitude = longitude,
                    clearance = clearance,
                    allowTokenRetry = true,
                )
            }
        }
    }

    private suspend fun sendStart(
        resume: Boolean,
        deviceId: String,
        latitude: Double?,
        longitude: Double?,
        clearance: ExamStartIntegrityGate.Clearance.Cleared,
        allowTokenRetry: Boolean,
    ) {
        startExamAttempt(
            examId = examId,
            passcode = null,
            deviceId = deviceId,
            latitude = latitude,
            longitude = longitude,
            integrityToken = clearance.integrityToken,
            integritySignals = clearance.signals,
        ).collect { result ->
            when (result) {
                is Resource.Loading -> Unit // starting already true from beginStart()

                is Resource.Success -> {
                    _uiState.update { it.copy(starting = false) }
                    val attemptId = result.data?.attemptId
                    if (attemptId != null) {
                        _effect.trySend(ExamDetailEffect.NavigateToRunner(examId, attemptId))
                    } else {
                        _uiState.update {
                            it.copy(startError = CbtErrors.UNEXPECTED_ERROR)
                        }
                    }
                }

                is Resource.Error -> when {
                    // The exam on screen predates the code the proctor set, so ask for it now.
                    CbtErrors.isWrongPasscode(result.message) -> {
                        _uiState.update { it.copy(starting = false) }
                        askForPasscode(resume)
                    }

                    allowTokenRetry && CbtErrors.isIntegrityTokenInvalid(result.code) -> {
                        val enforceIntegrity = _uiState.value.exam?.enforceIntegrity == true
                        val retry = integrityGate.clear(examId, deviceId, enforceIntegrity)
                        if (retry is ExamStartIntegrityGate.Clearance.Cleared) {
                            sendStart(resume, deviceId, latitude, longitude, retry, allowTokenRetry = false)
                        } else {
                            _uiState.update {
                                it.copy(starting = false, startError = result.message)
                            }
                        }
                    }

                    else -> _uiState.update {
                        it.copy(starting = false, startError = result.message)
                    }
                }

                else -> Unit
            }
        }
    }
}
