package com.android.domain.model.announcement

data class Announcement(
    val id: Int,
    val date: String,
    val title: String,
    val content: String,
    val excerpt: String,
    val link: String,
    val imageUrl: String?
)
