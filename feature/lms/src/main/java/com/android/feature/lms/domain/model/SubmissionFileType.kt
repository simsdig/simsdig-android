package com.android.feature.lms.domain.model

/**
 * MIME types the backend `POST /presigned` endpoint accepts for `type = SUBMISSION`.
 * The `fileType` field is a strict enum on the server — anything outside this set is
 * rejected with a 400 before any byte is uploaded, so the picker and a client-side
 * guard both key off this single source of truth.
 */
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

    /** Human-facing list of accepted formats, for error messages. */
    const val LABEL = "PDF, JPG, PNG, WEBP, CSV, atau Excel"

    /** Aliases some content providers return that map onto an allowed type. */
    private val ALIASES: Map<String, String> = mapOf(
        "image/jpg" to "image/jpeg",
        "image/pjpeg" to "image/jpeg",
    )

    /** Canonicalize a raw device MIME to an allowed value when possible. */
    fun normalize(mimeType: String): String =
        ALIASES[mimeType.lowercase()] ?: mimeType

    fun isAllowed(mimeType: String): Boolean = normalize(mimeType) in ALLOWED
}
