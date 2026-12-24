package com.android.feature.lms.domain.model

object SubmissionFileType {

    // Mirrors `allowedMimeTypes` in Core's src/server/schemas/presigned.ts, all of which it takes for a submission.
    // `fileType` is a strict enum on `POST /presigned`: anything else is a 400.
    val ALLOWED: List<String> = listOf(
        "image/jpeg",
        "image/png",
        "image/webp",
        "application/pdf",
        "text/csv",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "application/zip",
        "audio/mpeg",
        "audio/mp4",
        "video/mp4",
        "video/webm",
    )

    const val LABEL = "PDF, Word, Excel, PowerPoint, CSV, ZIP, gambar (JPG, PNG, WEBP), audio (MP3, M4A), " +
        "atau video (MP4, WEBM)"

    // Server `maxSizeByType.SUBMISSION`; checked before presigning to fail without a round trip.
    const val MAX_SIZE_BYTES: Long = 20L * 1024 * 1024

    const val MAX_SIZE_LABEL = "20MB"

    // Server `AUDIO_MAX_SIZE`, tighter than the limit above.
    const val MAX_AUDIO_SIZE_BYTES: Long = 10L * 1024 * 1024

    const val MAX_AUDIO_SIZE_LABEL = "10MB"

    // Server limit per submission (E-160012).
    const val MAX_ATTACHMENTS = 10

    private const val UNKNOWN_TYPE = "application/octet-stream"

    // What phones and file apps report instead of the server's name.
    private val ALIASES: Map<String, String> = mapOf(
        "image/jpg" to "image/jpeg",
        "image/pjpeg" to "image/jpeg",
        "text/comma-separated-values" to "text/csv",
        "application/csv" to "text/csv",
        "application/x-zip-compressed" to "application/zip",
        "application/x-zip" to "application/zip",
        "audio/mp3" to "audio/mpeg",
        "audio/x-m4a" to "audio/mp4",
        "audio/m4a" to "audio/mp4",
    )

    private val BY_EXTENSION: Map<String, String> = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "pdf" to "application/pdf",
        "csv" to "text/csv",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "zip" to "application/zip",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "mp4" to "video/mp4",
        "webm" to "video/webm",
    )

    // Types too wide to trust over the name: an Office file is a ZIP inside, and Android calls an .m4a audio/mpeg,
    // which the server refuses once it reads the first bytes (E-100026).
    private val NAME_DECIDES_WITHIN: Map<String, Set<String>> = mapOf(
        "application/zip" to setOf("docx", "xlsx", "pptx"),
        "audio/mpeg" to setOf("m4a"),
    )

    /** For the file picker, which hides a file whose reported type is not listed. */
    val PICKER_TYPES: List<String> = ALLOWED + ALIASES.keys + UNKNOWN_TYPE

    fun normalize(mimeType: String): String {
        val canonical = mimeType.substringBefore(';').trim().lowercase()
        return ALIASES[canonical] ?: canonical
    }

    /**
     * The server's type for a picked file, null when it takes none.
     * The name counts only where the reported type says too little.
     */
    fun resolve(mimeType: String?, fileName: String?): String? {
        val reported = normalize(mimeType.orEmpty())
        val extension = fileName.orEmpty().substringAfterLast('.', "").trim().lowercase()
        return when {
            reported.isEmpty() || reported == UNKNOWN_TYPE -> BY_EXTENSION[extension]
            extension in NAME_DECIDES_WITHIN[reported].orEmpty() -> BY_EXTENSION[extension]
            else -> reported.takeIf { it in ALLOWED }
        }
    }

    fun isAudio(type: String): Boolean = type.startsWith("audio/")
}
