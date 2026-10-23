package com.android.feature.directory.domain.model

import com.android.core.common.user.model.UserProfile

data class DirectoryUserDetail(
    val kind: DirectoryKind,
    val profileId: String,
    val account: DirectoryAccount,
    val type: DirectoryKind?,
    val profile: UserProfile,
    val schoolClass: DirectoryClass?,
    val roles: List<DirectoryRole>,
    val rolesAvailable: Boolean,
)

data class DirectoryAccount(
    val id: String,
    val name: String,
    val nickname: String?,
    val email: String?,
    val secondaryEmail: String?,
    val image: String?,
    val emailVerified: Boolean?,
    val active: Boolean,
    val mustChangePassword: Boolean?,
    val createdAt: String?,
    val updatedAt: String?,
)

data class DirectoryClass(
    val id: String,
    val name: String,
    val grade: Int?,
    val academicYear: String?,
)

data class DirectoryRole(
    val id: String,
    val name: String,
    val color: String?,
    val icon: String?,
)
