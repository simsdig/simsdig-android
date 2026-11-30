package com.android.feature.announcement.domain.model

data class AnnouncementDetail(
    val id: String,
    val slug: String,
    val title: String,
    val excerpt: String,
    val coverImageUrl: String?,
    val pinned: Boolean,
    val publishedAt: String,
    val category: PostCategory?,
    val tags: List<PostTag>,
    val contentHtml: String,
    val attachments: List<PostAttachment>
) {
    // The gallery keys its photos by URL, and the web lets the same photo be attached twice, so a repeat
    // is shown once instead of crashing the list on a duplicate key.
    val photos: List<PostAttachment> = attachments
        .filter { it.isPhoto && it.url.isNotBlank() }
        .distinctBy { it.url }

    /** Files such as a PDF, listed under the photos; a repeat is listed once, like a photo. */
    val documents: List<PostAttachment> = attachments
        .filter { it.isDocument && it.url.isNotBlank() }
        .distinctBy { it.url }
}
