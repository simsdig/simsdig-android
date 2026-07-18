package com.android.feature.announcement.data.mapper

import com.android.feature.announcement.data.remote.dto.AnnouncementDetailDto
import com.android.feature.announcement.data.remote.dto.AnnouncementDetailResponse
import com.android.feature.announcement.data.remote.dto.AnnouncementFeedResponse
import com.android.feature.announcement.data.remote.dto.AnnouncementItemDto
import com.android.feature.announcement.data.remote.dto.AttachmentDto
import com.android.feature.announcement.data.remote.dto.CategoryDto
import com.android.feature.announcement.data.remote.dto.TagDto
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.model.AnnouncementDetail
import com.android.feature.announcement.domain.model.PostAttachment
import com.android.feature.announcement.domain.model.PostCategory
import com.android.feature.announcement.domain.model.PostTag

/** DTO → domain mapping. All nullability from the wire is absorbed here. */
object AnnouncementMapper {

    fun toDomainList(response: AnnouncementFeedResponse): List<Announcement> =
        response.result?.map { it.toAnnouncement() } ?: emptyList()

    fun toDomain(response: AnnouncementDetailResponse): AnnouncementDetail? =
        response.result?.toAnnouncementDetail()

    private fun AnnouncementItemDto.toAnnouncement(): Announcement = Announcement(
        id = id.orEmpty(),
        slug = slug.orEmpty(),
        title = title.orEmpty(),
        excerpt = excerpt.orEmpty(),
        coverImageUrl = coverImageUrl,
        pinned = pinned ?: false,
        publishedAt = publishedAt.orEmpty(),
        category = category?.toDomain(),
        tags = tags?.map { it.toDomain() } ?: emptyList()
    )

    private fun AnnouncementDetailDto.toAnnouncementDetail(): AnnouncementDetail = AnnouncementDetail(
        id = id.orEmpty(),
        slug = slug.orEmpty(),
        title = title.orEmpty(),
        excerpt = excerpt.orEmpty(),
        coverImageUrl = coverImageUrl,
        pinned = pinned ?: false,
        publishedAt = publishedAt.orEmpty(),
        category = category?.toDomain(),
        tags = tags?.map { it.toDomain() } ?: emptyList(),
        contentHtml = contentHtml.orEmpty(),
        attachments = attachments?.mapNotNull { it.toDomainOrNull() } ?: emptyList()
    )

    private fun CategoryDto.toDomain(): PostCategory =
        PostCategory(id = id.orEmpty(), slug = slug.orEmpty(), name = name.orEmpty())

    private fun TagDto.toDomain(): PostTag =
        PostTag(id = id.orEmpty(), slug = slug.orEmpty(), name = name.orEmpty())

    private fun AttachmentDto.toDomainOrNull(): PostAttachment? {
        val safeUrl = url ?: return null
        return PostAttachment(type = type.orEmpty(), url = safeUrl)
    }
}
