package com.android.feature.achievement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.UpdateAchievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class UpdateAchievementUseCase(
    private val achievementRepository: AchievementRepository
) {
    operator fun invoke(req: UpdateAchievement): Flow<Resource<Achievement>> = flow {
        emit(Resource.Loading())
        emit(achievementRepository.updateAchievement(req))
    }
}
