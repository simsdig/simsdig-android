package com.android.feature.achievement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetMyAchievementsUseCase(
    private val achievementRepository: AchievementRepository
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<List<Achievement>>> = flow {
        emit(Resource.Loading())
        val result = achievementRepository.getMyAchievements(forceRefresh)
        emit(result)
    }
}
