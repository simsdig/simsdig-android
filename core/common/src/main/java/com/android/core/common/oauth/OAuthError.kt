package com.android.core.common.oauth

import org.json.JSONObject

/**
 * The body a refused OAuth request answers with (RFC 6749 section 5.2).
 *
 * Parsed by hand rather than through Gson for the same reason [com.android.core.common.error.ApiErrorEnvelope]
 * is: the body may not be JSON at all — a proxy's HTML page, an empty 502 — and a parser that
 * throws there would turn a server hiccup into a crash on the sign-in screen.
 *
 * [error] is the only field the app branches on. [errorDescription] is free text written for a
 * developer, so it is logged and never shown as-is to a reader.
 */
data class OAuthError(
    val error: String? = null,
    val errorDescription: String? = null,
) {

    /**
     * True when the server is saying this credential is finished, not that the request was
     * malformed or that it is having a bad day.
     *
     * `invalid_grant` is the refresh token itself: revoked from the account security menu, expired
     * after 30 unused days, replayed and torn down with its family, or belonging to an account that
     * was deactivated. `invalid_client` and `unauthorized_client` mean this build's client id no
     * longer exists or is disabled on that school. Nothing else is terminal: a `429`, a 5xx or an
     * `invalid_request` is a reason to fail this one call and keep the session.
     */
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
