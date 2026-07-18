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
)
