package com.android.feature.attendance.ui.scan

/**
 * The lesson-attendance QR (shown by the teacher) encodes the server-composed
 * `sessionId:code:timestamp` string verbatim (per CR-225) — the raw scanned value is both the
 * source of the `sessionId` path segment and the `payload` sent back to the verify endpoint,
 * which re-parses it server-side.
 */
internal data class ScannedAttendancePayload(val sessionId: String, val payload: String)

internal fun parseAttendanceQrPayload(raw: String): ScannedAttendancePayload? {
    val sessionId = raw.substringBefore(':', missingDelimiterValue = "").takeIf { it.isNotBlank() }
        ?: return null
    return ScannedAttendancePayload(sessionId, raw)
}
