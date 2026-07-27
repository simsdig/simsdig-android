package com.android.feature.classroster.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Shared response envelope used across the whole backend: { success, result, meta, message, errors }.
 */
data class ClassRosterListResponse<T>(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("result") val result: List<T>? = null,
    @SerializedName("meta") val meta: ClassRosterMeta? = null,
    @SerializedName("message") val message: String? = null,
)

data class ClassRosterObjectResponse<T>(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("result") val result: T? = null,
    @SerializedName("message") val message: String? = null,
)

data class ClassRosterMeta(
    @SerializedName("page") val page: Int? = null,
    @SerializedName("limit") val limit: Int? = null,
    @SerializedName("total") val total: Int? = null,
)
