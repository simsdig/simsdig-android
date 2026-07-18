package com.android.core.common.session.model

data class UserAuth(
    val emailVerified: Boolean?,
    val image: String?,
    val secondaryEmail: String?,
    val permissions: List<String?>?,
    val roles: List<String?>?,
    val name: String?,
    val active: Boolean?,
    val id: String?,
    val email: String?,
)
