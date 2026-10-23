package com.android.core.common.error

/**
 * Matching for the envelope's `code`. Core renamed the prefix `CR-` to `E-` (CR-641) and kept the digits.
 * Never compare the code string with `==`: go through [matches], which ignores the prefix, so a build works on either side of Core's deploy (AND-94).
 */
object ApiErrorCode {

    private const val PREFIX = "E-"
    private const val LEGACY_PREFIX = "CR-"

    fun serial(code: String?): String? {
        val trimmed = code?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return trimmed.removePrefix(PREFIX).removePrefix(LEGACY_PREFIX)
    }

    fun matches(code: String?, expected: String): Boolean = serial(code) == serial(expected)
}
