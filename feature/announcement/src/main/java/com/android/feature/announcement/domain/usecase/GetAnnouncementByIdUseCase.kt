package com.android.feature.announcement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.announcement.domain.model.AnnouncementDetail
import com.android.feature.announcement.domain.repository.AnnouncementRepository
import kotlinx.coroutines.flow.Flow

class GetAnnouncementByIdUseCase(
    private val repository: AnnouncementRepository
) {
    operator fun invoke(postId: String): Flow<Resource<AnnouncementDetail>> {
        return repository.getAnnouncementById(postId)
    }
}
