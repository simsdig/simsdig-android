package com.android.core.common.upload

data class CreatePresigned(
    val fileName: String? = null,
    val fileSize: Long? = null,
    val type: String? = null,
    val fileType: String? = null,
    val acl: String? = null
)
