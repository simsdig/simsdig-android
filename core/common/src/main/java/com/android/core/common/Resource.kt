package com.android.core.common

data class FieldError(val field: String, val message: String)

sealed class Resource<T>(
    val data: T? = null,
    val message: String? = null
) {
    class Idle<T> : Resource<T>()

    class Success<T>(data: T) : Resource<T>(data)

    class Loading<T>(data: T? = null) : Resource<T>(data)

    class Error<T>(
        message: String,
        data: T? = null,
        // isUnauthorized: the session is dead. fieldErrors: per-input messages from the envelope.
        // isOffline: a real connectivity drop, so a caller can queue the request for replay.
        // isRefused: Core read the request and turned it down, see ApiErrorEnvelope.isRefusal.
        // code: the envelope's registry code, for a caller that branches on the refusal. Compare it
        // with ApiErrorCode.matches, never the message, which carries the code stamped on its end.
        val isUnauthorized: Boolean = false,
        val fieldErrors: List<FieldError> = emptyList(),
        val isOffline: Boolean = false,
        val isRefused: Boolean = false,
        val code: String? = null
    ) : Resource<T>(data, message)
}
