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

    // Buffered so a same-frame result + navigate pair is never dropped (see roombooking precedent).
    private val _effect = Channel<ExamDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var examId: String = ""
    private var started = false

    /** Called once with the nav args carried over from the exam list. */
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

    /** Pull-to-refresh. Worth having here and not just on the list: `displayStatus` is recomputed
     *  server-side against the clock, so this is how a student waiting on a scheduled exam sees the
     *  start button appear without backing out. */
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
                            // The nav arg is the list's snapshot, taken whenever that screen last
                            // loaded; the fetched exam carries the server's own recomputed status,
                            // which is the one the CTA should follow.
                            displayStatus = result.data?.displayStatus ?: it.displayStatus,
                            error = null,
                        )
                    }

                    is Resource.Error -> _uiState.update {
                        // A failed refresh leaves the exam already on screen alone — the error state
                        // is for a first load that has nothing to show.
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

    /**
     * Resumes an in-progress attempt or starts a fresh one directly when no passcode is required;
     * hands off to the passcode screen only when the exam actually gates on one (AND-48).
     */
    fun onPrimaryAction() {
        val state = _uiState.value
        when (state.primaryAction) {
            ExamDetailAction.RESUME -> beginStart()
            ExamDetailAction.VIEW_RESULT -> _effect.trySend(
                ExamDetailEffect.NavigateToResult(
                    examId = examId,
                    attemptId = state.attemptId.orEmpty(),
                    locked = state.attemptStatus == ExamAttemptStatus.LOCKED,
                )
            )
            ExamDetailAction.START -> if (state.exam?.requiresPasscode == true) {
                _effect.trySend(
                    ExamDetailEffect.NavigateToPasscode(
                        examId = examId,
                        requireLocation = state.exam.requireLocation,
                        enforceIntegrity = state.exam.enforceIntegrity,
                    )
                )
            } else {
                beginStart()
            }
            null -> Unit
        }
    }

    /** Called back once [ExamDetailEffect.RequestLocationPermission] resolved to a grant. */
    fun onLocationPermissionGranted() {
        viewModelScope.launch {
            val location = locationService.getCurrentLocation()
            if (location == null) {
                _uiState.update {
                    it.copy(
                        starting = false,
                        startError = CbtErrors.LOCATION_UNAVAILABLE,
                        locationUnavailable = true,
                        integrityRecheckable = false,
                    )
                }
            } else {
                attemptStart(passcode = null, latitude = location.latitude, longitude = location.longitude)
            }
        }
    }

    /** Called back once [ExamDetailEffect.RequestLocationPermission] resolved to a denial (soft or permanent). */
    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                starting = false,
                startError = CbtErrors.LOCATION_REQUIRED,
                locationUnavailable = false,
                integrityRecheckable = false,
            )
        }
    }

    /** "Cek ulang" after a recoverable device-integrity refusal (AND-64): the student turned the
     *  offending setting off and wants another go without restarting the app. Re-runs the whole
     *  start path — the gate is inside it, so the check is fresh by construction. */
    fun recheckIntegrity() = onPrimaryAction()

    /**
     * Resume, or a fresh start with no passcode step — both call [attemptStart] with no passcode.
     * When the exam's `requireLocation` is true (AND-53), a location fix must be obtained first;
     * the screen requests permission in response to [ExamDetailEffect.RequestLocationPermission]
     * and reports the outcome via [onLocationPermissionGranted]/[onLocationPermissionDenied]. The
     * passcode path's own location gate lives in `ExamStartViewModel` instead, since this method
     * is never reached when a passcode is required.
     */
    private fun beginStart() {
        if (_uiState.value.starting) return
        _uiState.update {
            it.copy(starting = true, startError = null, locationUnavailable = false, integrityRecheckable = false)
        }
        if (_uiState.value.exam?.requireLocation == true) {
            _effect.trySend(ExamDetailEffect.RequestLocationPermission)
        } else {
            attemptStart(passcode = null)
        }
    }

    private fun attemptStart(passcode: String?, latitude: Double? = null, longitude: Double? = null) {
        viewModelScope.launch {
            val deviceId = devicePreferences.getOrCreateDeviceId()
            val enforceIntegrity = _uiState.value.exam?.enforceIntegrity == true

            // The device-integrity gate (AND-64/65/66) sits here, before the request goes out, so a
            // refusal reads as an actionable message in the same error slot rather than as a start
            // that succeeds and fails later.
            when (val clearance = integrityGate.clear(examId, deviceId, enforceIntegrity)) {
                is ExamStartIntegrityGate.Clearance.Blocked -> _uiState.update {
                    it.copy(
                        starting = false,
                        startError = clearance.findings.joinToString("\n\n") { finding -> finding.signal.message },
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
                    // A CR-310049 rejection is the one integrity refusal worth retrying, and the
                    // retry has to carry a freshly minted token — which re-running the gate is what
                    // produces. Once only, so a server stuck on that code can't loop.
                    allowTokenRetry = true,
                )
            }
        }
    }

    private suspend fun sendStart(
        passcode: String?,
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
                is Resource.Loading -> Unit // starting already true from beginStart()

                is Resource.Success -> {
                    _uiState.update { it.copy(starting = false) }
                    val attemptId = result.data?.attemptId
                    if (attemptId != null) {
                        _effect.trySend(ExamDetailEffect.NavigateToRunner(examId, attemptId))
                    } else {
                        _uiState.update {
                            it.copy(startError = CbtErrors.UNEXPECTED_ERROR, locationUnavailable = false)
                        }
                    }
                }

                is Resource.Error ->
                    if (allowTokenRetry && result.message == CbtErrors.INTEGRITY_TOKEN_INVALID) {
                        val enforceIntegrity = _uiState.value.exam?.enforceIntegrity == true
                        val retry = integrityGate.clear(examId, deviceId, enforceIntegrity)
                        if (retry is ExamStartIntegrityGate.Clearance.Cleared) {
                            sendStart(passcode, deviceId, latitude, longitude, retry, allowTokenRetry = false)
                        } else {
                            _uiState.update {
                                it.copy(starting = false, startError = result.message, locationUnavailable = false)
                            }
                        }
                    } else {
                        _uiState.update {
                            it.copy(starting = false, startError = result.message, locationUnavailable = false)
                        }
                    }

                else -> Unit
            }
        }
    }
}
