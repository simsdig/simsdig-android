package com.android.feature.profile.data.remote.dto

import com.google.gson.annotations.SerializedName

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

/** [ip] may be an empty string rather than null. */
data class ActiveSessionDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("current") val current: Boolean? = null,
    @field:SerializedName("ip") val ip: String? = null,
    @field:SerializedName("browserName") val browserName: String? = null,
    @field:SerializedName("osName") val osName: String? = null,
    @field:SerializedName("deviceType") val deviceType: String? = null,
    @field:SerializedName("deviceVendor") val deviceVendor: String? = null,
    @field:SerializedName("deviceModel") val deviceModel: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
    @field:SerializedName("updatedAt") val updatedAt: String? = null,
)

data class PasskeyDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("provider") val provider: String? = null,
    @field:SerializedName("createdAt") val createdAt: String? = null,
    @field:SerializedName("lastUsedAt") val lastUsedAt: String? = null,
)

data class LinkedAccountDto(
    @field:SerializedName("provider") val provider: String? = null,
    @field:SerializedName("email") val email: String? = null,
    @field:SerializedName("linkedAt") val linkedAt: String? = null,
)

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
    @field:SerializedName("method") val method: String? = null,
    @field:SerializedName("timestamp") val timestamp: String? = null,
)

data class RenamePasskeyRequest(
    @field:SerializedName("name") val name: String,
)
