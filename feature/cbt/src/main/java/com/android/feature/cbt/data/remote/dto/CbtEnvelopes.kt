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

/** Envelope for endpoints returning a single object rather than a list, e.g. attempt-start. */
data class CbtObjectResponse<T>(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("errors") val errors: List<CbtErrorDetailDto>? = null,
    @SerializedName("result") val result: T? = null,
)

/** One entry of the envelope's `errors[]`; `field` is `_root` for a non-field (guard) failure. */
data class CbtErrorDetailDto(
    @SerializedName("code") val code: String? = null,
    @SerializedName("field") val field: String? = null,
    @SerializedName("message") val message: String? = null,
)
