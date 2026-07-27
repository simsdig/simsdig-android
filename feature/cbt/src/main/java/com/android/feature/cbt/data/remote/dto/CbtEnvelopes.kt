package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Shared response envelope used across the backend: { success, message, meta, errors, result }. */
data class CbtListResponse<T>(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("meta") val meta: CbtMetaDto? = null,
    @SerializedName("result") val result: List<T>? = null,
)

data class CbtMetaDto(
    @SerializedName("page") val page: Int? = null,
    @SerializedName("limit") val limit: Int? = null,
    @SerializedName("total") val total: Int? = null,
)
