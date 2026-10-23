package com.android.feature.directory.data.remote.dto

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

data class DirectoryUserDetailDto(
    @SerializedName("user") val user: DirectoryAccountDto? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("profile") val profile: JsonObject? = null,
    @SerializedName("roles") val roles: List<DirectoryRoleDto>? = null,
)

data class DirectoryAccountDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("nickname") val nickname: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("secondaryEmail") val secondaryEmail: String? = null,
    @SerializedName("image") val image: String? = null,
    @SerializedName("emailVerified") val emailVerified: Boolean? = null,
    @SerializedName("active") val active: Boolean? = null,
    @SerializedName("mustChangePassword") val mustChangePassword: Boolean? = null,
    @SerializedName("createdAt") val createdAt: String? = null,
    @SerializedName("updatedAt") val updatedAt: String? = null,
)

data class DirectoryRoleDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("icon") val icon: String? = null,
    @SerializedName("color") val color: String? = null,
)

data class DirectoryClassDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
)

data class DirectoryProfileDetailDto(
    @SerializedName("user") val user: DirectoryAccountDto? = null,
    @SerializedName("class") val schoolClass: DirectoryClassDetailDto? = null,
)
