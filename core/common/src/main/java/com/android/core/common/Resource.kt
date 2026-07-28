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
        val isUnauthorized: Boolean = false,
        val fieldErrors: List<FieldError> = emptyList(),
        // Set by a repository when the failure is a genuine connectivity drop (IOException),
        // so a caller can decide to queue the request for offline replay instead of just
        // surfacing an error (see feature/attendance's offline punch queue).
        val isOffline: Boolean = false
    ) : Resource<T>(data, message)
}
