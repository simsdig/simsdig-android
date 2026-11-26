package com.android.feature.achievement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetAchievementsUseCase(
    private val achievementRepository: AchievementRepository
) {
    operator fun invoke(status: String? = null): Flow<Resource<List<Achievement>>> = flow {
        emit(Resource.Loading())
        emit(achievementRepository.getAchievements(status))
    }
}
