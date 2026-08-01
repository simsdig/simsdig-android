package com.android.feature.directory.data.remote.dto

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

/**
 * `GET /api/users/{userId}` → `{ user, type, profile, roles }`.
 *
 * `profile` stays a raw [JsonObject]: which of Student/Teacher/Staff it is depends on the sibling
 * `type` field, and the mapper resolves it with the shared Gson rather than a second polymorphic
 * adapter. (The `named("retrofit")` Gson already registers one for `/api/users/me`'s `Result`, but
 * that deserializer drops `roles`, which is the whole reason this endpoint is read separately.)
 */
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

/**
 * Core returns only `{ id, name, icon, color }` per role from `roleRepository.getByUserId` —
 * `permissions` is not part of that select, so it is not modelled here.
 */
data class DirectoryRoleDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("icon") val icon: String? = null,
    @SerializedName("color") val color: String? = null,
)

/** `class` on the role-scoped student detail. */
data class DirectoryClassDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("grade") val grade: Int? = null,
    @SerializedName("academicYear") val academicYear: String? = null,
)

/**
 * `GET /api/students|teachers|staff/{id}` → the profile row itself, with `user` (and, for a
 * student, `class`) nested inside it. The profile fields sit at the top level, so the same
 * [JsonObject] is read twice: once for these envelopes and once as the typed profile.
 */
data class DirectoryProfileDetailDto(
    @SerializedName("user") val user: DirectoryAccountDto? = null,
    @SerializedName("class") val schoolClass: DirectoryClassDetailDto? = null,
)
