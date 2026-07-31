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
)

data class PresignedResponseDto(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("result") val result: PresignedResultDto? = null,
    @SerializedName("message") val message: String? = null,
)

data class PresignedResultDto(
    @SerializedName("uploadUrl") val uploadUrl: String? = null,
    // Same-origin authenticated route (/api/files/<key>) for a still-staged object (CR-485) — not a
    // durable public URL. Sent straight through as `fileUrl` below so the server can promote it.
    @SerializedName("previewUrl") val previewUrl: String? = null,
    @SerializedName("key") val key: String? = null,
)

// ---- Submission write payloads ----

/**
 * Body for `POST /assignments/{assignmentId}/submissions`. The endpoint declares an
 * `application/json` requestBody, so it must be sent even when empty: a bodiless Retrofit `@POST`
 * emits `Content-Length: 0` with no `Content-Type`, which the server-side JSON validator rejects.
 * [textContent] stays null for a file-only turn-in (Gson omits nulls → `{}`, a valid JSON object).
 */
data class CreateSubmissionRequestDto(
    @SerializedName("textContent") val textContent: String? = null,
)

// (matches POST /assignment-submissions/{id}/attachments)

// `kind` is REQUIRED by the backend (enum FILE|LINK); omitting it → 400. `key` is not part of the
// attachment schema (backend ignores it), so file identity travels via fileUrl — which post-CR-485
// must carry the staged `previewUrl`, not a permanent CDN URL, so the server can promote it.
data class AddAttachmentRequestDto(
    @SerializedName("kind") val kind: String = "FILE",
    @SerializedName("fileUrl") val fileUrl: String,
    @SerializedName("fileName") val fileName: String,
    @SerializedName("fileSize") val fileSize: Long? = null,
    @SerializedName("mimeType") val mimeType: String? = null,
)
