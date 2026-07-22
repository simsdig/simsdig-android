package com.android.feature.lms.domain.model

enum class MaterialType {
    DOCUMENT, VIDEO, LINK, TEXT, OTHER;

    companion object {
        fun fromString(value: String?): MaterialType = when (value?.uppercase()) {
            "DOCUMENT", "PDF", "FILE" -> DOCUMENT
            "VIDEO" -> VIDEO
            "LINK", "URL" -> LINK
            "TEXT" -> TEXT
            else -> OTHER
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
    val attachments: List<LmsAttachment>,
    val isCompleted: Boolean,
    val authorName: String,
    val createdAt: String,
)

/** A downloadable/openable attachment (material file or submission file). */
data class LmsAttachment(
    val id: String,
    val name: String,
    val url: String,
    val type: MaterialType,
)
