package com.android.feature.cbt.ui.examstart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.data.local.CbtDevicePreferences
import com.android.feature.cbt.data.repository.CbtErrors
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

class ExamStartViewModel(
    private val startExamAttempt: StartExamAttemptUseCase,
    private val devicePreferences: CbtDevicePreferences,
    private val locationService: LocationService,
    private val integrityGate: ExamStartIntegrityGate,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamStartUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ExamStartEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var examId: String = ""
    private var started = false

    private var enforceIntegrity: Boolean = false

    fun start(examId: String, requireLocation: Boolean, enforceIntegrity: Boolean, resume: Boolean) {
        if (started) return
        started = true
        this.examId = examId
        this.enforceIntegrity = enforceIntegrity
        _uiState.update { it.copy(resume = resume, requireLocation = requireLocation) }
    }

    fun onLocationAccessChange(access: ExamLocationAccess) = _uiState.update {
        when {
            it.locationAccess == access -> it
            // Only the no-fix message is about location; an integrity refusal keeps its buttons.
            it.submitError == CbtErrors.LOCATION_UNAVAILABLE -> it.copy(locationAccess = access, submitError = null)
            else -> it.copy(locationAccess = access)
        }
    }

    fun onPasscodeChange(value: String) = _uiState.update {
        it.copy(passcode = value.uppercase().take(MAX_PASSCODE_LENGTH), submitError = null)
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        if (state.passcode.isBlank()) {
            _uiState.update {
                it.copy(
                    submitError = "Masukkan kode akses ujian",
                    integrityRecheckable = false,
                    integrityOpensDeveloperOptions = false,
                )
            }
            return
        }

        // Taken at the tap, so the code sent is the one submitted even if the state changes during the GPS wait.
        val passcode = state.passcode
        _uiState.update {
            it.copy(
                submitting = true,
                submitError = null,
                integrityRecheckable = false,
                integrityOpensDeveloperOptions = false,
            )
        }

        viewModelScope.launch {
            // Before the location fix, so a phone that cannot save the id is told without a GPS wait.
            val deviceId = devicePreferences.getOrCreateDeviceId() ?: run {
                _uiState.update { it.copy(submitting = false, submitError = CbtErrors.DEVICE_ID_UNAVAILABLE) }
                return@launch
            }
            val location = if (_uiState.value.requireLocation) {
                locationService.getStartLocation() ?: run {
                    _uiState.update { it.copy(submitting = false, submitError = CbtErrors.LOCATION_UNAVAILABLE) }
                    return@launch
                }
            } else {
                null
            }
            beginStart(
                passcode = passcode,
                deviceId = deviceId,
                latitude = location?.latitude,
                longitude = location?.longitude,
            )
        }
    }

    fun recheckIntegrity() = submit()

    private suspend fun beginStart(passcode: String, deviceId: String, latitude: Double?, longitude: Double?) {
        when (val clearance = integrityGate.clear(examId, deviceId, enforceIntegrity)) {
            is ExamStartIntegrityGate.Clearance.Blocked -> _uiState.update {
                it.copy(
                    submitting = false,
                    submitError = clearance.message,
                    integrityRecheckable = clearance.recheckable,
                    integrityOpensDeveloperOptions = clearance.opensDeveloperOptions,
                )
            }

            is ExamStartIntegrityGate.Clearance.Cleared -> sendStart(
                passcode = passcode,
                deviceId = deviceId,
                latitude = latitude,
                longitude = longitude,
                clearance = clearance,
                allowTokenRetry = true,
            )
        }
    }

    private suspend fun sendStart(
        passcode: String,
        deviceId: String,
        latitude: Double?,
        longitude: Double?,
        clearance: ExamStartIntegrityGate.Clearance.Cleared,
        allowTokenRetry: Boolean,
    ) {
        startExamAttempt(
            examId = examId,
            passcode = passcode,
            deviceId = deviceId,
            latitude = latitude,
            longitude = longitude,
            integrityToken = clearance.integrityToken,
            integritySignals = clearance.signals,
        ).collect { result ->
            when (result) {
                is Resource.Loading -> Unit // submitting already true from submit()

                is Resource.Success -> {
                    _uiState.update { it.copy(submitting = false) }
                    val attemptId = result.data?.attemptId
                    if (attemptId != null) {
                        _effect.trySend(ExamStartEffect.NavigateToRunner(examId, attemptId))
                    } else {
                        _uiState.update {
                            it.copy(submitError = CbtErrors.UNEXPECTED_ERROR)
                        }
                    }
                }

                is Resource.Error ->
                    if (allowTokenRetry && CbtErrors.isIntegrityTokenInvalid(result.code)) {
                        val retry = integrityGate.clear(examId, deviceId, enforceIntegrity)
                        if (retry is ExamStartIntegrityGate.Clearance.Cleared) {
                            sendStart(passcode, deviceId, latitude, longitude, retry, allowTokenRetry = false)
                        } else {
                            _uiState.update {
                                it.copy(submitting = false, submitError = result.message)
                            }
                        }
                    } else {
                        _uiState.update {
                            it.copy(submitting = false, submitError = result.message)
                        }
                    }

                else -> Unit
            }
        }
    }

    private companion object {
        const val MAX_PASSCODE_LENGTH = 64
    }
}
