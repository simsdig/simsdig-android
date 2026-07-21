package com.android.feature.lms.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Shared response envelope used across the whole backend: { success, result, meta, message, errors }.
 * (Confirmed from the app's existing DTOs; only the per-resource `result` fields are best-effort.)
 */
data class LmsListResponse<T>(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("result") val result: List<T>? = null,
    @SerializedName("meta") val meta: LmsMeta? = null,
    @SerializedName("message") val message: String? = null,
)

data class LmsObjectResponse<T>(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("result") val result: T? = null,
    @SerializedName("message") val message: String? = null,
)

data class LmsMeta(
    @SerializedName("page") val page: Int? = null,
    @SerializedName("limit") val limit: Int? = null,
    @SerializedName("total") val total: Int? = null,
    @SerializedName("totalPages") val totalPages: Int? = null,
)

// ---- Presigned upload (POST api/presigned → PUT uploadUrl on S3). Mirrors the app's letter/achievement flow. ----

data class PresignedRequestDto(
    @SerializedName("fileName") val fileName: String,
    @SerializedName("fileSize") val fileSize: Long,
    @SerializedName("type") val type: String,
    @SerializedName("fileType") val fileType: String,
    @SerializedName("acl") val acl: String,
)

data class PresignedResponseDto(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("result") val result: PresignedResultDto? = null,
    @SerializedName("message") val message: String? = null,
)

data class PresignedResultDto(
    @SerializedName("uploadUrl") val uploadUrl: String? = null,
    @SerializedName("fileUrl") val fileUrl: String? = null,
    @SerializedName("key") val key: String? = null,
)

// ---- Submission write payloads (matches POST /assignment-submissions/{id}/attachments) ----

// `kind` is REQUIRED by the backend (enum FILE|LINK); omitting it → 400. `key` is not part of the
// attachment schema (backend ignores it), so file identity travels via fileUrl.
data class AddAttachmentRequestDto(
    @SerializedName("kind") val kind: String = "FILE",
    @SerializedName("fileUrl") val fileUrl: String,
    @SerializedName("fileName") val fileName: String,
    @SerializedName("fileSize") val fileSize: Long? = null,
    @SerializedName("mimeType") val mimeType: String? = null,
)
