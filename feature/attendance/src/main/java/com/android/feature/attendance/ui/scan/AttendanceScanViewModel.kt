package com.android.feature.attendance.ui.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.attendance.domain.usecase.VerifyAttendanceSessionUseCase
import com.android.core.designsystem.components.toast.ToastType
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Debounces a scanned QR into a single verify call. [onQrCodeScanned] can be invoked repeatedly
 * from the camera analyzer thread while the same code is still in frame — the atomic
 * `isProcessing` flip via [getAndUpdate] is what actually prevents duplicate submissions, not the
 * UI-driven pause (which only catches up a frame or two later).
 */
class AttendanceScanViewModel(
    private val verifyAttendanceSessionUseCase: VerifyAttendanceSessionUseCase
) : ViewModel() {

    companion object {
        private const val SCAN_COOLDOWN_MS = 2000L
    }

    private val _uiState = MutableStateFlow(AttendanceScanUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceScanEffect>()
    val effect = _effect.receiveAsFlow()

    fun onQrCodeScanned(rawValue: String) {
        val wasAlreadyProcessing = _uiState.getAndUpdate { it.copy(isProcessing = true) }.isProcessing
        if (wasAlreadyProcessing) return

        val parsed = parseAttendanceQrPayload(rawValue)
        if (parsed == null) {
            viewModelScope.launch {
                _effect.send(
                    AttendanceScanEffect.ShowToast(
                        "QR tidak valid untuk presensi pelajaran. Arahkan kamera ke kode yang benar untuk mencoba lagi.",
                        ToastType.ERROR
                    )
                )
                delay(SCAN_COOLDOWN_MS)
                _uiState.update { it.copy(isProcessing = false) }
            }
            return
        }

        viewModelScope.launch {
            verifyAttendanceSessionUseCase(parsed.sessionId, parsed.payload).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _effect.send(
                            AttendanceScanEffect.ShowToast(
                                resource.data?.message ?: "Presensi pelajaran berhasil dicatat",
                                ToastType.SUCCESS
                            )
                        )
                        _effect.send(AttendanceScanEffect.NavigateBack)
                    }
                    is Resource.Error -> {
                        // The backend doesn't expose a machine-readable "expired vs. rotated vs.
                        // wrong class" distinction (see AND-60 research), so the clearest retry
                        // path available is surfacing its message verbatim plus an explicit nudge
                        // to rescan — the code rotates on a timer, so a fresh scan is always live.
                        val backendMessage = resource.message?.trim()?.takeIf { it.isNotBlank() }
                            ?: "Gagal memverifikasi presensi"
                        _effect.send(
                            AttendanceScanEffect.ShowToast(
                                "$backendMessage. Kode QR berganti berkala — arahkan kamera ke kode terbaru untuk mencoba lagi.",
                                ToastType.ERROR
                            )
                        )
                        delay(SCAN_COOLDOWN_MS)
                        _uiState.update { it.copy(isProcessing = false) }
                    }
                    is Resource.Loading, is Resource.Idle -> Unit
                }
            }
        }
    }

    fun onToggleTorch() {
        _uiState.update { it.copy(torchOn = !it.torchOn) }
    }
}
