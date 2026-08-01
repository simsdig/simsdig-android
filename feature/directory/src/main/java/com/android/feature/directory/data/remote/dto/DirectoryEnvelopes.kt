package com.android.feature.directory.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Shared response envelope used across the whole backend: { success, result, meta, message, errors }.
 */
data class DirectoryListResponse<T>(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("result") val result: List<T>? = null,
    @SerializedName("meta") val meta: DirectoryMeta? = null,
    @SerializedName("message") val message: String? = null,
)

data class DirectoryObjectResponse<T>(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("result") val result: T? = null,
    @SerializedName("message") val message: String? = null,
)

/** `total` is the full match count, not a next-page flag — pagination is derived from it. */
data class DirectoryMeta(
    @SerializedName("page") val page: Int? = null,
    @SerializedName("limit") val limit: Int? = null,
    @SerializedName("total") val total: Int? = null,
)
