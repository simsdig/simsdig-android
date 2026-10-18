package com.android.feature.profile.data.remote.dto

import com.google.gson.annotations.SerializedName

// ---------- Responses ----------
// Standard SIMSDIG envelope { success, message, meta, result }. Every field is nullable: the mapper
// is the single place that validates and drops what it cannot use.

data class ActiveSessionListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<ActiveSessionDto?>? = null,
)

data class PasskeyListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<PasskeyDto?>? = null,
)

data class PasskeyResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: PasskeyDto? = null,
)

data class LinkedAccountListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<LinkedAccountDto?>? = null,
)

data class LoginHistoryListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: PageMetaDto? = null,
    @field:SerializedName("result") val result: List<LoginHistoryEntryDto?>? = null,
)

data class PageMetaDto(
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("total") val total: Int? = null,
)

/**
 * One live session of the caller's account (`GET /api/users/me/sessions`, SG-7). The token is never
 * part of it: a device is acted on by its [id]. [ip] may be an empty string rather than null.
 */
data class ActiveSessionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("current") val current: Boolean? = null,
    @field:SerializedName("ip") val ip: String? = null,
    @field:SerializedName("browserName") val browserName: String? = null,
    @field:SerializedName("osName") val osName: String? = null,
    @field:SerializedName("deviceType") val deviceType: String? = null,
    @field:SerializedName("deviceVendor") val deviceVendor: String? = null,
    @field:SerializedName("deviceModel") val deviceModel: String? = null,
    /** When the sign-in happened (`Session.signedInAt` on the server). */
    @field:SerializedName("createdAt") val createdAt: String? = null,
    /** Last activity, refreshed by the server at most once a day. */
    @field:SerializedName("updatedAt") val updatedAt: String? = null,
)

/** One passkey (`GET /api/users/me/passkeys`, SG-6). [name] is null until the user sets one. */
data class PasskeyDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("provider") val provider: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
    @field:SerializedName("lastUsedAt") val lastUsedAt: String? = null,
)

/** One Google or Apple link (`GET /api/users/me/accounts`). A provider may appear twice. */
data class LinkedAccountDto(
    @field:SerializedName("provider") val provider: String? = null,
    @field:SerializedName("email") val email: String? = null,
    @field:SerializedName("linkedAt") val linkedAt: String? = null,
)

/** One successful sign-in (`GET /api/users/me/login-history`). Failed attempts are never stored. */
data class LoginHistoryEntryDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("ip") val ip: String? = null,
    @field:SerializedName("country") val country: String? = null,
    @field:SerializedName("browserName") val browserName: String? = null,
    @field:SerializedName("osName") val osName: String? = null,
    @field:SerializedName("osVersion") val osVersion: String? = null,
    @field:SerializedName("deviceType") val deviceType: String? = null,
    @field:SerializedName("deviceVendor") val deviceVendor: String? = null,
    @field:SerializedName("deviceModel") val deviceModel: String? = null,
    /** `password`, `passkey`, `google` or `apple`; null on rows older than the method column. */
    @field:SerializedName("method") val method: String? = null,
    @field:SerializedName("timestamp") val timestamp: String? = null,
)

// ---------- Requests ----------

data class RenamePasskeyRequest(
    @field:SerializedName("name") val name: String,
)
