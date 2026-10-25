package com.android.core.common.oauth

import org.json.JSONObject

/**
 * RFC 6749 section 5.2 error body, parsed by hand: it may not be JSON (a proxy's HTML, an empty 502) and must not crash sign-in.
 * [errorDescription] is developer text, logged and never shown.
 */
data class OAuthError(
    val error: String? = null,
    val errorDescription: String? = null,
) {

    val isTerminal: Boolean
        get() = error in TERMINAL_ERRORS

    companion object {
        private val TERMINAL_ERRORS = setOf("invalid_grant", "invalid_client", "unauthorized_client")

        fun parse(body: String?): OAuthError {
            if (body.isNullOrBlank()) return OAuthError()
            return try {
                val json = JSONObject(body)
                OAuthError(
                    error = json.optString("error").trim().ifBlank { null },
                    errorDescription = json.optString("error_description").trim().ifBlank { null },
                )
            } catch (_: Exception) {
                OAuthError()
            }
        }
    }
}
