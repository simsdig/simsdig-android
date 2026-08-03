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

/**
 * Drives the generic Core QR scanner: it takes a decoded string, posts it, and decides whether the
 * camera keeps running.
 *
 * It has no idea what any payload means. The string goes out verbatim and the outcome is whatever
 * the server dispatched to — including a type this build cannot render, which is a result to show,
 * not a failure.
 */
class QrScannerViewModel(
    private val scanQr: ScanQrUseCase,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QrScannerUiState())
    val uiState = _uiState.asStateFlow()

    /**
     * The last payload posted. The analyser fires several times a second while a code is in frame,
     * and a Core code only changes every 3 seconds, so without this one glance at a projector would
     * spend the whole per-minute scan allowance on the same string.
     */
    private var lastPostedPayload: String? = null

    /** Timestamps of recent posts, for the self-imposed ceiling below the server's 10/minute. */
    private val recentPosts = ArrayDeque<Long>()

    private var cooldownJob: Job? = null
    private var hintJob: Job? = null

    /** Called for every decoded frame. Most are repeats of a code already handled. */
    fun onQrCodeDetected(payload: String) {
        if (_uiState.value.isPaused) return
        if (payload == lastPostedPayload) return
        submit(payload)
    }

    fun toggleTorch() = _uiState.update { it.copy(torchOn = !it.torchOn) }

    /** Acknowledges a finished scan and puts the camera back to work. */
    fun dismissOutcome() {
        // The acknowledged code is cleared rather than remembered: a student who wants to scan the
        // same still-projected code again (say after "sudah tercatat") gets to.
        lastPostedPayload = null
        _uiState.update { it.copy(outcome = null, hint = null) }
    }

    private fun submit(payload: String) {
        val heldSeconds = secondsUntilSlotFree()
        if (heldSeconds > 0) {
            // Held back before the server would have to refuse us. Hitting the real limit costs a
            // full minute of refusals, which is the one failure that can genuinely cost a student
            // their mark while they are standing in front of a working code.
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

        // A failure that never reached the server says nothing about the code itself, so let the
        // same payload be posted again once the network is back.
        if (refusal.code == null) lastPostedPayload = null

        if (refusal.cooldownSeconds > 0) {
            holdScanning(refusal.message, refusal.cooldownSeconds)
            return
        }

        _uiState.update { it.copy(isSubmitting = false, hint = refusal.message) }
        clearHintAfterDelay()
    }

    /** Pauses scanning for [seconds], counting down under the viewfinder. */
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

    /**
     * 0 when another post is allowed right now, otherwise how long until the oldest post in the
     * window ages out. Deliberately one below the server's ceiling, leaving a spare attempt for the
     * scan that actually lands.
     */
    private fun secondsUntilSlotFree(): Int {
        val cutoff = now() - RATE_WINDOW_MS
        while (recentPosts.isNotEmpty() && recentPosts.first() < cutoff) recentPosts.removeFirst()
        if (recentPosts.size < MAX_POSTS_PER_WINDOW) return 0

        val freesAt = recentPosts.first() + RATE_WINDOW_MS
        return ((freesAt - now() + 999) / 1_000).toInt().coerceAtLeast(1)
    }

    private companion object {
        const val HINT_VISIBLE_MS = 2_500L

        /** The server refuses an 11th scan in a minute (`CR-520012`); stop one short of that. */
        const val MAX_POSTS_PER_WINDOW = 9
        const val RATE_WINDOW_MS = 60_000L
    }
}
