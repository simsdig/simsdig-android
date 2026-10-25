package com.android.core.common.error

import com.android.core.common.FieldError
import org.json.JSONObject

/**
 * The parsed body of a non-2xx response (CR-457). Behaviour is pinned on the code, never on the HTTP status,
 * which Core states is transport metadata that may be normalised later.
 */
data class ApiErrorEnvelope(
    val message: String? = null,
    val errors: List<ApiError> = emptyList(),
) {

    val rootErrors: List<ApiError> get() = errors.filter { it.isRoot }

    val fieldErrors: List<ApiError> get() = errors.filterNot { it.isRoot }

    val primary: ApiError? get() = rootErrors.firstOrNull() ?: errors.firstOrNull()

    val code: String? get() = primary?.code

    /**
     * True when the session itself is gone. Deliberately narrow, see [SESSION_DEAD_CODES]: most auth-shaped errors are ordinary form refusals.
     * `E-100003` is excluded: an expired access token is renewed by [com.android.core.network.TokenAuthenticator].
     */
    val forcesReLogin: Boolean
        get() = errors.any { error -> SESSION_DEAD_CODES.any { ApiErrorCode.matches(error.code, it) } }

    /** What to show the reader. Root errors win; otherwise field messages are joined, since a validation refusal's detail lives only in `errors[]`. */
    fun displayMessage(fallback: String): String {
        val shown = rootErrors.ifEmpty { errors }.mapNotNull { it.display() }.distinct()
        if (shown.isNotEmpty()) return shown.joinToString(" — ")
        return ApiError.withCode(message, code) ?: ApiError.withCode(fallback, code) ?: fallback
    }

    fun toFieldErrors(): List<FieldError> = fieldErrors.mapNotNull { error ->
        val field = error.field?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val message = error.display() ?: return@mapNotNull null
        FieldError(field, message)
    }

    companion object {
        const val UNAUTHENTICATED = "E-100003"

        const val ACCOUNT_DEACTIVATED = "E-100013"

        /** Only the deactivated account; an unauthenticated response is answered by refreshing the token. */
        private val SESSION_DEAD_CODES = listOf(ACCOUNT_DEACTIVATED)

        fun httpError(httpCode: Int): String = "Terjadi kesalahan: $httpCode"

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

        fun messageFor(httpCode: Int, body: String?): String =
            parse(body).displayMessage(httpError(httpCode))

        /**
         * True when Core itself turned the request down: a dead session, or a 4xx carrying Core's envelope.
         * A bare 4xx may come from a captive portal or a filtering proxy, a 408 or 429 is worth retrying,
         * and a 5xx is Core failing, not refusing.
         */
        fun isRefusal(httpCode: Int, body: String?): Boolean = when (httpCode) {
            401 -> true
            408, 429 -> false
            in 400..499 -> parse(body).code != null
            else -> false
        }
    }
}
