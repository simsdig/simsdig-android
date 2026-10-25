package com.android.feature.lms.data.remote.dto

import com.google.gson.annotations.SerializedName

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
    // Authenticated route of a still-staged object (CR-485), not a durable URL: send as-is so the server can promote it.
    @SerializedName("previewUrl") val previewUrl: String? = null,
    @SerializedName("key") val key: String? = null,
)

// Must be sent even when empty: a bodiless @POST has no Content-Type, which the server rejects.
// A null [textContent] is omitted by Gson, giving a valid `{}`.
data class CreateSubmissionRequestDto(
    @SerializedName("textContent") val textContent: String? = null,
)

// A JSON `null` fails server validation, so clearing the answer sends `""`, never null.
data class UpdateSubmissionRequestDto(
    @SerializedName("textContent") val textContent: String,
)

// `kind` is required (FILE|LINK); omitting it is a 400. Gson drops the null half of each variant.
// A FILE's fileUrl must be the staged `previewUrl` (CR-485) so the server can promote it.
data class AddAttachmentRequestDto(
    @SerializedName("kind") val kind: String,
    @SerializedName("fileUrl") val fileUrl: String? = null,
    @SerializedName("fileName") val fileName: String? = null,
    @SerializedName("fileSize") val fileSize: Long? = null,
    @SerializedName("mimeType") val mimeType: String? = null,
    @SerializedName("linkUrl") val linkUrl: String? = null,
) {
    companion object {
        fun file(fileUrl: String, fileName: String, fileSize: Long, mimeType: String) =
            AddAttachmentRequestDto(
                kind = "FILE",
                fileUrl = fileUrl,
                fileName = fileName,
                fileSize = fileSize,
                mimeType = mimeType,
            )

        fun link(linkUrl: String) = AddAttachmentRequestDto(kind = "LINK", linkUrl = linkUrl)
    }
}
