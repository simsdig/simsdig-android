package com.android.feature.achievement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class CreateAchievementUseCase(
    private val achievementRepository: AchievementRepository
) {
    operator fun invoke(req: CreateAchievement): Flow<Resource<Achievement>> = flow {
        emit(Resource.Loading())
        val result = achievementRepository.createAchievement(req)
        emit(result)
    }
}
