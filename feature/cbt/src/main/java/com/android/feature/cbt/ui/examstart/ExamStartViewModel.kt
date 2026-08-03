package com.android.feature.cbt.ui.examstart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.data.local.CbtDevicePreferences
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.usecase.StartExamAttemptUseCase
import com.android.feature.cbt.util.ExamStartIntegrityGate
import com.android.feature.cbt.util.LocationService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Fresh-start-only: reached from the detail screen when the exam requires a passcode. */
class ExamStartViewModel(
    private val startExamAttempt: StartExamAttemptUseCase,
    private val devicePreferences: CbtDevicePreferences,
    private val locationService: LocationService,
    private val integrityGate: ExamStartIntegrityGate,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamStartUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so a same-frame result + navigate pair is never dropped (see roombooking precedent).
    private val _effect = Channel<ExamStartEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var examId: String = ""
    private var started = false

    // Carried over via nav args from the detail screen's already-loaded ExamDetail (AND-53/AND-64).
    private var requireLocation: Boolean = false
    private var enforceIntegrity: Boolean = false

    fun start(examId: String, requireLocation: Boolean, enforceIntegrity: Boolean) {
        if (started) return
        started = true
        this.examId = examId
        this.requireLocation = requireLocation
        this.enforceIntegrity = enforceIntegrity
    }

    /**
     * Uppercased here, not left to the keyboard. Server codes are always uppercase letters and the
     * start check is a strict string compare, but `KeyboardCapitalization.Characters` only shapes
     * the on-screen keyboard — a paste, dictation, a hardware keyboard or an IME that ignores the
     * hint all still deliver lowercase and would read as "kode akses salah". iOS uppercases on the
     * same grounds.
     */
    fun onPasscodeChange(value: String) = _uiState.update {
        it.copy(passcode = value.uppercase().take(MAX_PASSCODE_LENGTH), submitError = null)
    }

    fun submit() {
        val state = _uiState.value
        if (state.submitting) return
        if (state.passcode.isBlank()) {
            _uiState.update {
                it.copy(
                    submitError = "Masukkan kode akses ujian",
                    locationUnavailable = false,
                    integrityRecheckable = false,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                submitting = true,
                submitError = null,
                locationUnavailable = false,
                integrityRecheckable = false,
            )
        }
        if (requireLocation) {
            _effect.trySend(ExamStartEffect.RequestLocationPermission)
        } else {
            beginStart(latitude = null, longitude = null)
        }
    }

    /** Called back once [ExamStartEffect.RequestLocationPermission] resolved to a grant. */
    fun onLocationPermissionGranted() {
        viewModelScope.launch {
            val location = locationService.getCurrentLocation()
            if (location == null) {
                _uiState.update {
                    it.copy(
                        submitting = false,
                        submitError = CbtErrors.LOCATION_UNAVAILABLE,
                        locationUnavailable = true,
                        integrityRecheckable = false,
                    )
                }
            } else {
                beginStart(latitude = location.latitude, longitude = location.longitude)
            }
        }
    }

    /** Called back once [ExamStartEffect.RequestLocationPermission] resolved to a denial (soft or permanent). */
    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                submitting = false,
                submitError = CbtErrors.LOCATION_REQUIRED,
                locationUnavailable = false,
                integrityRecheckable = false,
            )
        }
    }

    /** "Cek ulang" after a recoverable device-integrity refusal (AND-64) — the passcode is still in
     *  the field, so this is just [submit] with a fresh check. */
    fun recheckIntegrity() = submit()

    private fun beginStart(latitude: Double?, longitude: Double?) {
        val passcode = _uiState.value.passcode
        viewModelScope.launch {
            val deviceId = devicePreferences.getOrCreateDeviceId()

            // The same device-integrity gate the detail screen's direct-start path runs (AND-64
            // action 6), so the two ways into an attempt cannot drift apart.
            when (val clearance = integrityGate.clear(examId, deviceId, enforceIntegrity)) {
                is ExamStartIntegrityGate.Clearance.Blocked -> _uiState.update {
                    it.copy(
                        submitting = false,
                        submitError = clearance.findings.joinToString("\n\n") { finding -> finding.signal.message },
                        locationUnavailable = false,
                        integrityRecheckable = clearance.findings.all { finding -> finding.signal.recoverable },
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
                            it.copy(submitError = CbtErrors.UNEXPECTED_ERROR, locationUnavailable = false)
                        }
                    }
                }

                is Resource.Error ->
                    // A malformed/expired token is recoverable, but only with a freshly minted one:
                    // Play Integrity clears the verdicts of a token decoded twice. Once only.
                    if (allowTokenRetry && result.message == CbtErrors.INTEGRITY_TOKEN_INVALID) {
                        val retry = integrityGate.clear(examId, deviceId, enforceIntegrity)
                        if (retry is ExamStartIntegrityGate.Clearance.Cleared) {
                            sendStart(passcode, deviceId, latitude, longitude, retry, allowTokenRetry = false)
                        } else {
                            _uiState.update {
                                it.copy(submitting = false, submitError = result.message, locationUnavailable = false)
                            }
                        }
                    } else {
                        _uiState.update {
                            it.copy(submitting = false, submitError = result.message, locationUnavailable = false)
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
