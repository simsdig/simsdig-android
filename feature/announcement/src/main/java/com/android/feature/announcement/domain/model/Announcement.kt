package com.android.feature.announcement.domain.model

data class Announcement(
    val id: String,
    val slug: String,
    val title: String,
    val excerpt: String,
    val coverImageUrl: String?,
    val pinned: Boolean,
    val publishedAt: String,
    val category: PostCategory?,
    val tags: List<PostTag>
)
