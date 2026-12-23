package com.android.core.common.user.editor

fun profileFieldIdForServerPath(dotPath: String): String? {
    // A refused entry of a list arrives as `specialNeeds.0`, and the whole list is one input.
    val segments = dotPath.removePrefix("profile.").removePrefix("user.").split(".")
        .dropLastWhile { it.toIntOrNull() != null }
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
