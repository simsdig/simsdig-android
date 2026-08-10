package com.android.feature.lms.domain.model

/**
 * How a material is delivered — the backend `MaterialType` enum verbatim (prisma
 * `enum MaterialType` = TEXT|PDF|AUDIO|VIDEO|MEET_LINK).
 *
 * The detail screen branches on this to pick a renderer, so an unknown value has to decode to
 * something renderable rather than a type the `when` can't serve: it falls back to [TEXT], the
 * inline-HTML reader, exactly like iOS's `MaterialType.init(from:)`.
 */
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

/**
 * Whether an attachment is an uploaded file or an external link — the backend `AttachmentKind`
 * (FILE|LINK), carried by material, assignment and submission attachments alike. It decides both
 * which URL field holds the target and whether the target can be previewed in-app at all.
 */
enum class AttachmentKind {
    FILE, LINK;

    companion object {
        fun fromString(value: String?): AttachmentKind = when (value?.uppercase()) {
            "LINK", "URL" -> LINK
            else -> FILE
        }
    }
}

/** Material (materi) list-item within a course. */
data class Material(
    val id: String,
    val title: String,
    val type: MaterialType,
    val topicId: String?,   // null = ungrouped ("#") feed; resolved to a title via the course's Topic list
    val order: Int,         // sequence within its topic (or the ungrouped feed) — not a global course order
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
    /**
     * The reference the body renderer (PDF/audio/video) or the "join meeting" CTA points at.
     *
     * VIDEO and MEET_LINK are link-first — their `linkUrl` holds the YouTube/Meet URL and `fileUrl`
     * only fills in when the video was uploaded instead; every other type is file-first. Mirrors
     * iOS's `MaterialItem.openURL`.
     */
    val mediaReference: String
        get() = when (type) {
            MaterialType.VIDEO, MaterialType.MEET_LINK -> linkUrl.ifBlank { fileUrl }
            else -> fileUrl.ifBlank { linkUrl }
        }
}

/** A downloadable/openable attachment (material file, assignment file, or submission file). */
data class LmsAttachment(
    val id: String,
    val name: String,
    val url: String,
    val kind: AttachmentKind,
    val mimeType: String,
) {
    /** Explicit name, else the file name off the URL path, else the raw URL — iOS `displayName`. */
    val displayName: String
        get() = name.ifBlank { url.substringBefore('?').substringAfterLast('/').ifBlank { url } }

    /**
     * A PDF goes to the in-app PDF viewer: `PdfRenderer` throws on anything else, and that failure
     * used to surface as an empty dialog. `mimeType` is only sent by the newer attachment schemas,
     * so the file name is a fallback.
     */
    val isPdf: Boolean
        get() = kind == AttachmentKind.FILE && (
            mimeType.equals("application/pdf", ignoreCase = true) ||
                displayName.endsWith(".pdf", ignoreCase = true)
            )

    /** A picture, which the preview dialog can show directly — the web's `isImageAttachment`. */
    val isImage: Boolean
        get() = kind == AttachmentKind.FILE && (
            mimeType.startsWith("image/", ignoreCase = true) ||
                IMAGE_EXTENSIONS.any { displayName.endsWith(it, ignoreCase = true) }
            )

    /**
     * Openable without leaving the app. Everything else — a .docx, an audio file, a link — is handed
     * to whichever app owns the format, since there is no renderer here that could do better.
     */
    val isPreviewable: Boolean
        get() = isPdf || isImage

    private companion object {
        /** Kept a little wider than the web's list: Android decodes these natively too. */
        val IMAGE_EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp", ".heic")
    }
}
