package com.android.feature.lms.domain.model

// `fileType` is a strict enum on the server's `POST /presigned`: anything else is a 400.
object SubmissionFileType {

    val ALLOWED: List<String> = listOf(
        "application/pdf",
        "image/jpeg",
        "image/png",
        "image/webp",
        "text/csv",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    )

    const val LABEL = "PDF, JPG, PNG, WEBP, CSV, atau Excel"

    // Server `maxSizeByType.SUBMISSION`; checked before presigning to fail without a round trip.
    const val MAX_SIZE_BYTES: Long = 20L * 1024 * 1024

    const val MAX_SIZE_LABEL = "20MB"

    // Server limit per submission (E-160012).
    const val MAX_ATTACHMENTS = 10

    private val ALIASES: Map<String, String> = mapOf(
        "image/jpg" to "image/jpeg",
        "image/pjpeg" to "image/jpeg",
    )

    fun normalize(mimeType: String): String =
        ALIASES[mimeType.lowercase()] ?: mimeType

    fun isAllowed(mimeType: String): Boolean = normalize(mimeType) in ALLOWED
}
