package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.announcement.Announcement
import kotlinx.coroutines.flow.Flow

interface AnnouncementRepository {
    fun getAnnouncements(page: Int, perPage: Int, search: String? = null): Flow<Resource<List<Announcement>>>
    fun getAnnouncementById(id: Int): Flow<Resource<Announcement>>
}
