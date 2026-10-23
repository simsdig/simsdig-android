package com.android.feature.lms.domain.model

// An unknown value falls back to [TEXT] so the detail screen always has a renderer.
enum class MaterialType {
    TEXT, PDF, AUDIO, VIDEO, MEET_LINK;

    companion object {
        fun fromString(value: String?): MaterialType = when (value?.uppercase()) {
            "PDF" -> PDF
            "AUDIO" -> AUDIO
            "VIDEO" -> VIDEO
            "MEET_LINK", "MEETLINK" -> MEET_LINK
            else -> TEXT
        }
    }
}

enum class AttachmentKind {
    FILE, LINK;

    companion object {
        fun fromString(value: String?): AttachmentKind = when (value?.uppercase()) {
            "LINK", "URL" -> LINK
            else -> FILE
        }
    }
}

data class Material(
    val id: String,
    val title: String,
    val type: MaterialType,
    val topicId: String?,
    val order: Int,
    val isCompleted: Boolean,
    val createdAt: String? = null,
)

data class MaterialDetail(
    val id: String,
    val title: String,
    val type: MaterialType,
    val contentHtml: String,
    val fileUrl: String,
    val fileName: String,
    val linkUrl: String,
    val attachments: List<LmsAttachment>,
    val isCompleted: Boolean,
    val authorName: String,
    val createdAt: String,
) {
    // VIDEO and MEET_LINK are link-first (`linkUrl` holds the YouTube/Meet URL); the rest file-first.
    val mediaReference: String
        get() = when (type) {
            MaterialType.VIDEO, MaterialType.MEET_LINK -> linkUrl.ifBlank { fileUrl }
            else -> fileUrl.ifBlank { linkUrl }
        }
}

data class LmsAttachment(
    val id: String,
    val name: String,
    val url: String,
    val kind: AttachmentKind,
    val mimeType: String,
) {
    val displayName: String
        get() = name.ifBlank { url.substringBefore('?').substringAfterLast('/').ifBlank { url } }

    // PdfRenderer throws on anything else. `mimeType` is only sent by newer schemas: name is the fallback.
    val isPdf: Boolean
        get() = kind == AttachmentKind.FILE && (
            mimeType.equals("application/pdf", ignoreCase = true) ||
                displayName.endsWith(".pdf", ignoreCase = true)
            )

    val isImage: Boolean
        get() = kind == AttachmentKind.FILE && (
            mimeType.startsWith("image/", ignoreCase = true) ||
                IMAGE_EXTENSIONS.any { displayName.endsWith(it, ignoreCase = true) }
            )

    val isPreviewable: Boolean
        get() = isPdf || isImage

    private companion object {
        val IMAGE_EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp", ".heic")
    }
}
