package com.android.feature.achievement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetAchievementDetailUseCase(
    private val achievementRepository: AchievementRepository
) {
    operator fun invoke(achievementId: String): Flow<Resource<Achievement>> = flow {
        emit(Resource.Loading())
        emit(achievementRepository.getAchievement(achievementId))
    }
}
