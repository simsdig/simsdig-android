package com.android.core.common.upload.remote.dto

import com.google.gson.annotations.SerializedName

data class PresignedRequest(
    @field:SerializedName("fileName") val fileName: String? = null,
    @field:SerializedName("fileSize") val fileSize: Long? = null,
    @field:SerializedName("acl") val acl: String? = null,
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("fileType") val fileType: String? = null,
)

// The `meta` envelope field the backend also returns is intentionally omitted (never read here);
// Gson ignores unmapped JSON fields.
data class PresignedResponse(
    @field:SerializedName("result") val result: ResultPresigned? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("errors") val errors: List<String?>? = null
)

data class ResultPresigned(
    @field:SerializedName("uploadUrl") val uploadUrl: String? = null,
    @field:SerializedName("fileUrl") val fileUrl: String? = null,
    @field:SerializedName("key") val key: String? = null,
    @field:SerializedName("expiresIn") val expiresIn: Int? = null,
)
