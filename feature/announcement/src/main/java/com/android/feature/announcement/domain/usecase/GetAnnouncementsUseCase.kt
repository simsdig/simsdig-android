package com.android.feature.announcement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.repository.AnnouncementRepository
import kotlinx.coroutines.flow.Flow

class GetAnnouncementsUseCase(
    private val repository: AnnouncementRepository
) {
    operator fun invoke(
        page: Int = 1,
        limit: Int = 15,
        forceRefresh: Boolean = false,
    ): Flow<Resource<List<Announcement>>> {
        return repository.getAnnouncements(page, limit, forceRefresh)
    }
}
