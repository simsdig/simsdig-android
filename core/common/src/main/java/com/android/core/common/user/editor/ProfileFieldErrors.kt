package com.android.core.common.user.editor

/**
 * Maps a backend validation error's dot path onto the [EditProfileField.id] it belongs to, so a
 * server rejection lands on the offending input instead of a single banner over the whole form.
 *
 * Core answers a failed `PATCH /api/users/me` or `PATCH /api/users/{id}` with
 * `errors: [{ code, message, field }]`, where `field` is a path such as `profile.father.nik`,
 * `profile.address.postalCode` or `user.email`. The field ids the builder emits flatten that path
 * with an underscore, and rename `taxNumber` to `npwp`, so the two need reconciling in one place —
 * both editors read the same envelope.
 *
 * Best effort by design: an unrecognised path falls back to its last segment, which matches every
 * top-level column. A path that matches no field on screen is the caller's to fall back on.
 */
fun profileFieldIdForServerPath(dotPath: String): String? {
    val segments = dotPath.removePrefix("profile.").removePrefix("user.").split(".")
    val leaf = segments.lastOrNull()?.takeIf { it.isNotBlank() } ?: return null
    val root = segments.first()
    return when {
        segments.size >= 2 && root in PARENT_ROOTS -> "${root}_$leaf"
        root == "address" && leaf == "postalCode" -> "address_postal_code"
        segments.size >= 2 && root == "address" -> "address_$leaf"
        leaf == "taxNumber" -> "npwp"
        else -> leaf
    }
}

private val PARENT_ROOTS = setOf("father", "mother", "guardian")
