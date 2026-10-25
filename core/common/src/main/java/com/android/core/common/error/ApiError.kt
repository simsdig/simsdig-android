package com.android.core.common.error

/** One entry of the envelope's `errors[]`. Never empty on a failure: without field detail the server sends one `_root` entry (CR-457). */
data class ApiError(
    val code: String? = null,
    val field: String? = null,
    val message: String? = null,
) {

    /** Spelled `this.field` because a bare `field` in a getter is Kotlin's backing-field keyword. */
    val isRoot: Boolean get() = this.field.isNullOrBlank() || this.field == ROOT_FIELD

    fun display(): String? = withCode(message, code)

    companion object {
        const val ROOT_FIELD = "_root"

        fun withCode(message: String?, code: String?): String? {
            val text = message?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val trimmedCode = code?.trim()?.takeIf { it.isNotEmpty() } ?: return text
            return if (text.contains(trimmedCode)) text else "$text ($trimmedCode)"
        }
    }
}
