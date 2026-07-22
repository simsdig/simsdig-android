package com.android.feature.attendance.ui.scan

import org.json.JSONException
import org.json.JSONObject

/**
 * The lesson-attendance QR (shown by the teacher) encodes a JSON object combining the session
 * id (used as the verify URL's path segment) and the rotating verification payload — the
 * scanning client has no other way to learn which session a bare QR belongs to.
 */
internal data class ScannedAttendancePayload(val sessionId: String, val payload: String)

internal fun parseAttendanceQrPayload(raw: String): ScannedAttendancePayload? {
    return try {
        val json = JSONObject(raw)
        val sessionId = json.optString("sessionId").takeIf { it.isNotBlank() } ?: return null
        val payload = json.optString("payload").takeIf { it.isNotBlank() } ?: return null
        ScannedAttendancePayload(sessionId, payload)
    } catch (e: JSONException) {
        null
    }
}
