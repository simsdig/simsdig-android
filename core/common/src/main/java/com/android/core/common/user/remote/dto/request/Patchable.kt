package com.android.core.common.user.remote.dto.request

/**
 * Marks a request body with [Patchable] fields for PatchableTypeAdapterFactory. Needed because Gson drops nulls,
 * so without an explicit null a field could be set but never cleared.
 */
interface PatchableBody

sealed class Patchable<out T> {
    data object Unset : Patchable<Nothing>()
    data object Null : Patchable<Nothing>()
    data class Value<out T>(val value: T) : Patchable<T>()

    companion object {
        fun <T : Any> ofNullable(value: T?): Patchable<T> =
            if (value == null) Null else Value(value)
    }
}
