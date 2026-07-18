package com.android.core.common.user.remote.dto.request

sealed class Patchable<out T> {
    data object Unset : Patchable<Nothing>()
    data object Null : Patchable<Nothing>()
    data class Value<out T>(val value: T) : Patchable<T>()

    companion object {
        fun <T : Any> ofNullable(value: T?): Patchable<T> =
            if (value == null) Null else Value(value)
    }
}
