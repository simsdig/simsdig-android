package com.android.domain.model.letter

data class Presigned(
    val success: Boolean? = null,
    val uploadUrl: String? = null,
    val fileUrl: String? = null,
    val message: String? = null,
    val errors: List<String?>? = null
)