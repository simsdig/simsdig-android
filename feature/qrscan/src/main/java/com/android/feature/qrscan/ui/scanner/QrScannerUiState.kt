package com.android.feature.qrscan.ui.scanner

import com.android.feature.qrscan.domain.model.QrScanRefusal
import com.android.feature.qrscan.domain.model.QrScanResult

data class QrScannerUiState(
    /** A payload is in flight. Scanning holds while it is, so one code is posted once. */
    val isSubmitting: Boolean = false,
    val torchOn: Boolean = false,
    /**
     * Inline, self-clearing note under the viewfinder after a refusal the user can scan their way
     * out of. Deliberately not a dialog: the camera is still running and the next rotation of the
     * code usually just works.
     */
    val hint: String? = null,
    /** Seconds left of a forced pause after the server's rate limit. 0 when not cooling down. */
    val cooldownSeconds: Int = 0,
    /** A finished scan waiting to be acknowledged. Non-null stops scanning until dismissed. */
    val outcome: QrScannerOutcome? = null,
) {
    /** Whether decoded frames are currently ignored. */
    val isPaused: Boolean get() = isSubmitting || outcome != null || cooldownSeconds > 0
}

/**
 * A scan the user has to acknowledge before the camera goes back to work.
 *
 * Note what is *not* here: anything about what was scanned. The scanner screen shows a result, it
 * does not know which feature produced it — that lives entirely in the result renderers, so a new
 * Core QR type reaches this screen without touching it.
 */
sealed interface QrScannerOutcome {

    /** The server resolved the code — including into a type this build cannot render. */
    data class Resolved(val result: QrScanResult) : QrScannerOutcome

    /** Refused in a way that re-aiming cannot fix. */
    data class Blocked(val refusal: QrScanRefusal) : QrScannerOutcome
}
