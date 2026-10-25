package com.android.feature.qrscan.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.feature.qrscan.domain.model.QrScanOutcome
import com.android.feature.qrscan.domain.model.QrScanRefusal
import com.android.feature.qrscan.domain.usecase.ScanQrUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class QrScannerViewModel(
    private val scanQr: ScanQrUseCase,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QrScannerUiState())
    val uiState = _uiState.asStateFlow()

    private var lastPostedPayload: String? = null

    private val recentPosts = ArrayDeque<Long>()

    private var cooldownJob: Job? = null
    private var hintJob: Job? = null

    fun onQrCodeDetected(payload: String) {
        if (_uiState.value.isPaused) return
        if (payload == lastPostedPayload) return
        submit(payload)
    }

    fun toggleTorch() = _uiState.update { it.copy(torchOn = !it.torchOn) }

    fun dismissOutcome() {
        lastPostedPayload = null
        _uiState.update { it.copy(outcome = null, hint = null) }
    }

    private fun submit(payload: String) {
        val heldSeconds = secondsUntilSlotFree()
        if (heldSeconds > 0) {
            holdScanning("Terlalu sering memindai. Tunggu sebentar, lalu arahkan lagi.", heldSeconds)
            return
        }

        lastPostedPayload = payload
        recentPosts.addLast(now())

        hintJob?.cancel()
        _uiState.update { it.copy(isSubmitting = true, hint = null) }

        viewModelScope.launch {
            when (val outcome = scanQr(payload)) {
                is QrScanOutcome.Resolved -> _uiState.update {
                    it.copy(isSubmitting = false, outcome = QrScannerOutcome.Resolved(outcome.result))
                }

                is QrScanOutcome.Refused -> onRefused(outcome.refusal)
            }
        }
    }

    private fun onRefused(refusal: QrScanRefusal) {
        if (!refusal.recoverable) {
            _uiState.update {
                it.copy(isSubmitting = false, hint = null, outcome = QrScannerOutcome.Blocked(refusal))
            }
            return
        }

        if (refusal.code == null) lastPostedPayload = null

        if (refusal.cooldownSeconds > 0) {
            holdScanning(refusal.message, refusal.cooldownSeconds)
            return
        }

        _uiState.update { it.copy(isSubmitting = false, hint = refusal.message) }
        clearHintAfterDelay()
    }

    private fun holdScanning(message: String, seconds: Int) {
        hintJob?.cancel()
        cooldownJob?.cancel()
        _uiState.update { it.copy(isSubmitting = false, hint = message, cooldownSeconds = seconds) }

        cooldownJob = viewModelScope.launch {
            var left = seconds
            while (left > 0) {
                delay(1_000)
                left -= 1
                _uiState.update { it.copy(cooldownSeconds = left) }
            }
            _uiState.update { it.copy(hint = null) }
        }
    }

    private fun clearHintAfterDelay() {
        hintJob?.cancel()
        hintJob = viewModelScope.launch {
            delay(HINT_VISIBLE_MS)
            _uiState.update { it.copy(hint = null) }
        }
    }

    // One below the server's ceiling, leaving a spare attempt for the scan that lands.
    private fun secondsUntilSlotFree(): Int {
        val cutoff = now() - RATE_WINDOW_MS
        while (recentPosts.isNotEmpty() && recentPosts.first() < cutoff) recentPosts.removeFirst()
        if (recentPosts.size < MAX_POSTS_PER_WINDOW) return 0

        val freesAt = recentPosts.first() + RATE_WINDOW_MS
        return ((freesAt - now() + 999) / 1_000).toInt().coerceAtLeast(1)
    }

    private companion object {
        const val HINT_VISIBLE_MS = 2_500L

        const val MAX_POSTS_PER_WINDOW = 9
        const val RATE_WINDOW_MS = 60_000L
    }
}
