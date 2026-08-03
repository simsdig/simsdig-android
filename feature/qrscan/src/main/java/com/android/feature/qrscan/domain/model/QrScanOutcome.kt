package com.android.feature.qrscan.domain.model

/**
 * The result of posting one decoded payload.
 *
 * A refusal is an ordinary outcome here, not an exception: a scanner points at whatever is in frame,
 * and the code on a projector rotates every 3 seconds, so "that code just went stale" is the common
 * case rather than the exceptional one. Modelling it as data (instead of an error string) is what
 * lets the UI keep the camera live for a refusal it can recover from and stop for one it cannot.
 */
sealed interface QrScanOutcome {

    /** The server recognised the payload and acted on it. */
    data class Resolved(val result: QrScanResult) : QrScanOutcome

    /** The server — or the network — refused it. */
    data class Refused(val refusal: QrScanRefusal) : QrScanOutcome
}

/**
 * A refused scan, already reduced to what the screen needs.
 *
 * @param code the envelope's `errors[0].code` (`CR-520xxx`), or null when the failure never reached
 *   the server (no connection) or carried no code. Kept for logging and triage.
 * @param message Indonesian, ready to show — written for a student holding a phone at a projector,
 *   not a copy of the server's terse wording.
 * @param recoverable whether re-aiming can still work. Recoverable failures leave the camera
 *   running so the next rotation just succeeds; the rest stop and ask the student to do something.
 * @param cooldownSeconds how long to hold off before posting again. Only ever set for the server's
 *   rate limit — scanning is paused (with a countdown) rather than grinding into further refusals.
 * @param alreadyDone the server refused because what the code asks for had already happened. A
 *   refusal by protocol, but the outcome the user wanted, so it is shown in a settled tone rather
 *   than as a problem to fix.
 */
data class QrScanRefusal(
    val code: String?,
    val message: String,
    val recoverable: Boolean,
    val cooldownSeconds: Int = 0,
    val alreadyDone: Boolean = false,
)
