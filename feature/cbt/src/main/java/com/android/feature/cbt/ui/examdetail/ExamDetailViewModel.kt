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
import com.android.feature.cbt.ui.components.ExamLocationAccess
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

    // Learnt from Core's refusal and kept across refreshes, which may still carry the exam from before the code.
    private var passcodeKnownRequired = false

    private val needsPasscode: Boolean
        get() = passcodeKnownRequired || _uiState.value.exam?.requiresPasscode == true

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

    fun onLocationAccessChange(access: ExamLocationAccess) = _uiState.update {
        when {
            it.locationAccess == access -> it
            // Only the no-fix message is about location; an integrity refusal keeps its buttons.
            it.startError == CbtErrors.LOCATION_UNAVAILABLE -> it.copy(locationAccess = access, startError = null)
            else -> it.copy(locationAccess = access)
        }
    }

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
        when (state.primaryAction) {
            ExamDetailAction.START, ExamDetailAction.RESUME -> enterAttempt(recheck = false)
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

    fun onViewProof() {
        val state = _uiState.value
        if (!state.proofAvailable) return
        _effect.trySend(ExamDetailEffect.NavigateToProof(examId, state.attemptId.orEmpty()))
    }

    /**
     * Runs the integrity check again. A passcode exam checks only the device, with no Play Integrity token,
     * and goes on to the code screen once that passes: the code screen runs the whole check with the code.
     */
    fun recheckIntegrity() = enterAttempt(recheck = true)

    // Core checks the code on every start call, and a resume is one (SG-480).
    private fun enterAttempt(recheck: Boolean) {
        if (_uiState.value.locationBlock != null) return
        val resume = when (_uiState.value.primaryAction) {
            ExamDetailAction.START -> false
            ExamDetailAction.RESUME -> true
            else -> return
        }
        when {
            !needsPasscode -> beginStart(resume)
            recheck -> recheckBeforePasscode(resume)
            else -> askForPasscode(resume)
        }
    }

    // What the last start left on this page does not apply to the code screen's start.
    private fun askForPasscode(resume: Boolean) {
        val exam = _uiState.value.exam ?: return
        _uiState.update {
            it.copy(startError = null, integrityRecheckable = false, integrityOpensDeveloperOptions = false)
        }
        _effect.trySend(
            ExamDetailEffect.NavigateToPasscode(
                examId = examId,
                requireLocation = exam.requireLocation,
                enforceIntegrity = exam.enforceIntegrity,
                resume = resume,
            )
        )
    }

    private fun recheckBeforePasscode(resume: Boolean) {
        if (!markStarting()) return
        viewModelScope.launch {
            val enforceIntegrity = _uiState.value.exam?.enforceIntegrity == true
            when (val clearance = integrityGate.clearOnDevice(enforceIntegrity)) {
                is ExamStartIntegrityGate.Clearance.Blocked -> showBlocked(clearance)
                is ExamStartIntegrityGate.Clearance.Cleared -> {
                    _uiState.update { it.copy(starting = false) }
                    askForPasscode(resume)
                }
            }
        }
    }

    /** False when a start is already under way. */
    private fun markStarting(): Boolean {
        if (_uiState.value.starting) return false
        _uiState.update {
            it.copy(
                starting = true,
                startError = null,
                integrityRecheckable = false,
                integrityOpensDeveloperOptions = false,
            )
        }
        return true
    }

    private fun showBlocked(clearance: ExamStartIntegrityGate.Clearance.Blocked) = _uiState.update {
        it.copy(
            starting = false,
            startError = clearance.message,
            integrityRecheckable = clearance.recheckable,
            integrityOpensDeveloperOptions = clearance.opensDeveloperOptions,
        )
    }

    private fun beginStart(resume: Boolean) {
        if (!markStarting()) return

        viewModelScope.launch {
            // Before the location fix, so a phone that cannot save the id is told without a GPS wait.
            val deviceId = devicePreferences.getOrCreateDeviceId() ?: run {
                _uiState.update { it.copy(starting = false, startError = CbtErrors.DEVICE_ID_UNAVAILABLE) }
                return@launch
            }
            val location = if (_uiState.value.exam?.requireLocation == true) {
                locationService.getStartLocation() ?: run {
                    _uiState.update { it.copy(starting = false, startError = CbtErrors.LOCATION_UNAVAILABLE) }
                    return@launch
                }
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
            is ExamStartIntegrityGate.Clearance.Blocked -> showBlocked(clearance)

            is ExamStartIntegrityGate.Clearance.Cleared -> sendStart(
                resume = resume,
                deviceId = deviceId,
                latitude = latitude,
                longitude = longitude,
                clearance = clearance,
                allowTokenRetry = true,
            )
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
                    // The exam on screen predates the code the proctor set: ask for it now, and from now on.
                    CbtErrors.isWrongPasscode(result) -> {
                        passcodeKnownRequired = true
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
