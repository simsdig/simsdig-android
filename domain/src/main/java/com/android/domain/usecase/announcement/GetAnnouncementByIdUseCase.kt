package com.android.domain.usecase.announcement

import com.android.domain.common.Resource
import com.android.domain.model.announcement.Announcement
import com.android.domain.repository.AnnouncementRepository
import kotlinx.coroutines.flow.Flow

class GetAnnouncementByIdUseCase(
    private val repository: AnnouncementRepository
) {
    operator fun invoke(id: Int): Flow<Resource<Announcement>> {
        return repository.getAnnouncementById(id)
    }
}
