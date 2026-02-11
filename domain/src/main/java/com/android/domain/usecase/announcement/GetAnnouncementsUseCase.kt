package com.android.domain.usecase.announcement

import com.android.domain.common.Resource
import com.android.domain.model.announcement.Announcement
import com.android.domain.repository.AnnouncementRepository
import kotlinx.coroutines.flow.Flow

class GetAnnouncementsUseCase(
    private val repository: AnnouncementRepository
) {
    operator fun invoke(page: Int = 1, perPage: Int = 10, search: String? = null): Flow<Resource<List<Announcement>>> {
        return repository.getAnnouncements(page, perPage, search)
    }
}
