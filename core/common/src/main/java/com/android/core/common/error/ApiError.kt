package com.android.core.common.error

/**
 * One entry of the API error envelope's `errors[]`.
 *
 * The array is never empty on a failure: when the server has no field-level detail it synthesises a
 * single entry with `field: "_root"` carrying the envelope message, so every refusal has exactly one
 * machine-readable [code] behind it (Core CR-457).
 */
data class ApiError(
    val code: String? = null,
    val field: String? = null,
    val message: String? = null,
) {

    /**
     * True when this error belongs to the screen as a whole rather than to one input.
     *
     * Spelled `this.field` because a bare `field` inside a getter is Kotlin's backing-field keyword,
     * not this class's property.
     */
    val isRoot: Boolean get() = this.field.isNullOrBlank() || this.field == ROOT_FIELD

    /**
     * The message as the reader should see it: the server's own Indonesian copy with the code
     * appended — `Presensi Anda untuk pertemuan ini sudah tercatat (E-520007)`.
     *
     * The suffix exists so a screenshot is a diagnosis. Several refusals share near-identical copy
     * (an unreadable QR is `E-520005`, `E-520006`, `E-520007` or `E-520009`), and without the code
     * a support report cannot say which one happened.
     */
    fun display(): String? = withCode(message, code)

    companion object {
        /** The `field` the server uses for an error that belongs to no single input. */
        const val ROOT_FIELD = "_root"

        /**
         * `message (code)`, skipping the suffix when there is no code and skipping the whole thing
         * when there is no message. A message that already quotes its code is left alone, so a
         * value passing through two layers is not stamped twice.
         */
        fun withCode(message: String?, code: String?): String? {
            val text = message?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val trimmedCode = code?.trim()?.takeIf { it.isNotEmpty() } ?: return text
            return if (text.contains(trimmedCode)) text else "$text ($trimmedCode)"
        }
    }
}
