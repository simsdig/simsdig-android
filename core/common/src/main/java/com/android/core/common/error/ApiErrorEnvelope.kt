package com.android.core.common.error

import com.android.core.common.FieldError
import org.json.JSONObject

/**
 * The parsed body of a non-2xx API response.
 *
 * Every failure the server produces carries a code registry entry (Core CR-457): a human message
 * for the reader and an `E-<dd><nnnn>` code for whoever has to diagnose the screenshot. This is the
 * one place the app turns that envelope into something to show, so a code suffix does not have to
 * be remembered separately in each of the dozen feature error mappers.
 *
 * Behaviour is pinned on the code, never on the HTTP status: Core states the status is transport
 * metadata that may be normalised later, and a status-derived rule would break silently when it is.
 */
data class ApiErrorEnvelope(
    val message: String? = null,
    val errors: List<ApiError> = emptyList(),
) {

    /** Errors that belong to the screen rather than to one input. */
    val rootErrors: List<ApiError> get() = errors.filter { it.isRoot }

    /** Errors naming an input, by the server's dot-path (`profile.father.nik`). */
    val fieldErrors: List<ApiError> get() = errors.filterNot { it.isRoot }

    /** The error that best represents this failure — the first root one, else simply the first. */
    val primary: ApiError? get() = rootErrors.firstOrNull() ?: errors.firstOrNull()

    /** The registry code of [primary], or null when the server sent none. */
    val code: String? get() = primary?.code

    /**
     * True when the failure means the session itself is gone, so there is nothing the reader can do
     * on this screen and the only useful reaction is to send them back to login.
     *
     * Deliberately narrow — see [SESSION_DEAD_CODES]. Most of what looks auth-shaped (a wrong
     * current password, an email already taken, a device already signed out) is an ordinary form
     * refusal, and logging someone out over it would destroy the session they still have.
     *
     * `E-100003` was here until SG-4 and is not any more. It is what an expired OAuth access token
     * comes back as, and an expired access token is now something the app renews without the reader
     * noticing — see [com.android.core.network.TokenAuthenticator]. Treating it as a dead session
     * here would sign the user out an hour into every day, before the refresh it triggers has even
     * been tried.
     */
    val forcesReLogin: Boolean
        get() = errors.any { error -> SESSION_DEAD_CODES.any { ApiErrorCode.matches(error.code, it) } }

    /**
     * What to show the reader: the server's own copy, each message carrying its code.
     *
     * Root errors win when there are any — they are the statement about the request as a whole.
     * Otherwise the field messages are joined, because a validation refusal whose detail is only in
     * `errors[]` would otherwise reach the reader as the envelope's generic "Unprocessable Entity".
     * [fallback] is the last resort, so a surface never renders a blank string.
     */
    fun displayMessage(fallback: String): String {
        val shown = rootErrors.ifEmpty { errors }.mapNotNull { it.display() }.distinct()
        if (shown.isNotEmpty()) return shown.joinToString(" — ")
        return ApiError.withCode(message, code) ?: ApiError.withCode(fallback, code) ?: fallback
    }

    /** The field errors as the UI layer consumes them, message already code-suffixed. */
    fun toFieldErrors(): List<FieldError> = fieldErrors.mapNotNull { error ->
        val field = error.field?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val message = error.display() ?: return@mapNotNull null
        FieldError(field, message)
    }

    companion object {
        /** `E-100003` — the session is not authenticated (shared block). */
        const val UNAUTHENTICATED = "E-100003"

        /** `E-100013` — the account was deactivated; a valid session no longer buys anything. */
        const val ACCOUNT_DEACTIVATED = "E-100013"

        /**
         * Only the deactivated account. An unauthenticated response is answered by refreshing the
         * token, not by ending the session; [UNAUTHENTICATED] is kept as a constant because the
         * error mappers still name it.
         */
        private val SESSION_DEAD_CODES = listOf(ACCOUNT_DEACTIVATED)

        /** The last-resort copy when the server said nothing usable at all. */
        fun httpError(httpCode: Int): String = "Terjadi kesalahan: $httpCode"

        /**
         * Reads an error body. A body that is missing, empty, or not the envelope at all (an HTML
         * error page from a proxy, a truncated response) parses to an empty envelope rather than
         * throwing — the caller still gets its fallback message.
         */
        fun parse(body: String?): ApiErrorEnvelope {
            if (body.isNullOrBlank()) return ApiErrorEnvelope()
            return try {
                val json = JSONObject(body)
                val array = json.optJSONArray("errors")
                val errors = buildList {
                    for (i in 0 until (array?.length() ?: 0)) {
                        val entry = array?.optJSONObject(i) ?: continue
                        add(
                            ApiError(
                                code = entry.optString("code").trim().ifBlank { null },
                                field = entry.optString("field").trim().ifBlank { null },
                                message = entry.optString("message").trim().ifBlank { null },
                            ),
                        )
                    }
                }
                ApiErrorEnvelope(
                    message = json.optString("message").trim().ifBlank { null },
                    errors = errors,
                )
            } catch (_: Exception) {
                ApiErrorEnvelope()
            }
        }

        /**
         * The whole job in one call, for the feature error mappers: parse [body] and render
         * `<message> (<code>)`, falling back to the status when the body says nothing.
         */
        fun messageFor(httpCode: Int, body: String?): String =
            parse(body).displayMessage(httpError(httpCode))
    }
}
