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
        val fieldErrors: List<FieldError> = emptyList()
    ) : Resource<T>(data, message)
}
