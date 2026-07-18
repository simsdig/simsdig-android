package com.android.core.common.session.model

data class Session (
    val ipAddress: String?,
    val userAgent: String?,
    val id: String?,
    val userId: String?,
    val expiresAt: String?,
    val token: String?
)
