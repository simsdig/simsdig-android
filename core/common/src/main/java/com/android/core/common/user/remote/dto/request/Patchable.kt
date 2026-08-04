package com.android.core.common.user.remote.dto.request

/**
 * Marks a request body that carries [Patchable] fields, so
 * [com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory] handles it wherever
 * it lives. The factory recognises this package by name for the current-user DTOs that predate the
 * marker; anything outside it — a feature module's own PATCH body — says so by implementing this.
 *
 * Needed because Gson drops a null field unless `serializeNulls` is on, and the shared instance
 * leaves it off: without an explicit null there is no way to *clear* a field, only to set one.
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
