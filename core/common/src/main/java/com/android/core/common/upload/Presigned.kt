package com.android.core.common.upload

data class Presigned(
    val success: Boolean? = null,
    val uploadUrl: String? = null,
    val fileUrl: String? = null,
    val key: String? = null,
    val message: String? = null,
    val errors: List<String?>? = null
)
