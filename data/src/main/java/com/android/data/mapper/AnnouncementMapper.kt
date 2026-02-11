package com.android.data.mapper

import com.android.data.source.remote.dto.response.AnnouncementResponse
import com.android.domain.model.announcement.Announcement

object AnnouncementMapper {
    fun toDomain(response: AnnouncementResponse): Announcement {
        return Announcement(
            id = response.id,
            date = response.date,
            title = response.title.rendered,
            content = response.content.rendered,
            excerpt = response.excerpt.rendered,
            link = response.link,
            imageUrl = response.embedded?.featuredMedia?.firstOrNull()?.sourceUrl
        )
    }

    fun toDomainList(responses: List<AnnouncementResponse>): List<Announcement> {
        return responses.map { toDomain(it) }
    }
}
