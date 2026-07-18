package com.android.feature.announcement.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Post-feed envelope. The `meta`/`errors` envelope fields the backend also returns are
 * intentionally omitted — this feature paginates client-side (page+limit) and never reads them,
 * and Gson ignores unmapped JSON fields.
 */
data class AnnouncementFeedResponse(
    @field:SerializedName("result") val result: List<AnnouncementItemDto>? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null
)

data class AnnouncementItemDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("slug") val slug: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("excerpt") val excerpt: String? = null,
    @field:SerializedName("coverImageUrl") val coverImageUrl: String? = null,
    @field:SerializedName("pinned") val pinned: Boolean? = null,
    @field:SerializedName("publishedAt") val publishedAt: String? = null,
    @field:SerializedName("category") val category: CategoryDto? = null,
    @field:SerializedName("tags") val tags: List<TagDto>? = null
)

data class AnnouncementDetailResponse(
    @field:SerializedName("result") val result: AnnouncementDetailDto? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null
)

data class AnnouncementDetailDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("slug") val slug: String? = null,
    @field:SerializedName("title") val title: String? = null,
    @field:SerializedName("excerpt") val excerpt: String? = null,
    @field:SerializedName("coverImageUrl") val coverImageUrl: String? = null,
    @field:SerializedName("pinned") val pinned: Boolean? = null,
    @field:SerializedName("publishedAt") val publishedAt: String? = null,
    @field:SerializedName("category") val category: CategoryDto? = null,
    @field:SerializedName("tags") val tags: List<TagDto>? = null,
    @field:SerializedName("contentHtml") val contentHtml: String? = null,
    @field:SerializedName("attachments") val attachments: List<AttachmentDto>? = null
)

data class CategoryDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("slug") val slug: String? = null,
    @field:SerializedName("name") val name: String? = null
)

data class TagDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("slug") val slug: String? = null,
    @field:SerializedName("name") val name: String? = null
)

data class AttachmentDto(
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("url") val url: String? = null
)
