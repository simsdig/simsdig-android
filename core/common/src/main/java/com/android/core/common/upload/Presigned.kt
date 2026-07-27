package com.android.core.common.upload

data class Presigned(
    val success: Boolean? = null,
    val uploadUrl: String? = null,
    // Staged/authenticated preview route (CR-485) — not a durable public URL. See ResultPresigned.
    val previewUrl: String? = null,
    val key: String? = null,
    val message: String? = null,
    val errors: List<String?>? = null
)
