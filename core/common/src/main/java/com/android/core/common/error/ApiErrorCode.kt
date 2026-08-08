package com.android.core.common.error

/**
 * Matching for the `code` inside the API error envelope's `errors[]`.
 *
 * Core renamed the prefix from `CR-` to `E-` (Core CR-641) because `CR-` is also a YouTrack project
 * key, so an error code in a log read as a ticket reference. Only the prefix moved: the 2-digit
 * domain block and the 4-digit serial keep their digits, so `CR-520006` and `E-520006` name the
 * same refusal.
 *
 * The app's constants are written with the new `E-` prefix, but every comparison goes through
 * [matches], which ignores the prefix entirely (AND-94). Accepting both is deliberate: a build in
 * the field keeps recognising its errors whichever side of Core's deploy it is on, so this release
 * does not have to be timed against that deploy.
 */
object ApiErrorCode {

    private const val PREFIX = "E-"
    private const val LEGACY_PREFIX = "CR-"

    /** `E-520006` / `CR-520006` → `520006`; a code with neither prefix is returned as-is. */
    fun serial(code: String?): String? {
        val trimmed = code?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return trimmed.removePrefix(PREFIX).removePrefix(LEGACY_PREFIX)
    }

    /** True when [code] names the same error as [expected], whichever prefix either one carries. */
    fun matches(code: String?, expected: String): Boolean = serial(code) == serial(expected)
}
