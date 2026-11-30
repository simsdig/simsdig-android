package com.android.feature.announcement.domain.repository

import com.android.core.common.Resource
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.model.AnnouncementDetail
import kotlinx.coroutines.flow.Flow

interface AnnouncementRepository {
    fun getAnnouncements(page: Int, limit: Int, forceRefresh: Boolean = false): Flow<Resource<List<Announcement>>>
    fun getAnnouncementBySlug(slug: String): Flow<Resource<AnnouncementDetail>>
    fun getAnnouncementById(postId: String): Flow<Resource<AnnouncementDetail>>
}
