package com.android.feature.achievement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class VerifyAchievementUseCase(
    private val achievementRepository: AchievementRepository
) {
    operator fun invoke(
        achievementId: String,
        approve: Boolean,
        note: String? = null
    ): Flow<Resource<Achievement>> = flow {
        emit(Resource.Loading())
        emit(achievementRepository.verifyAchievement(achievementId, approve, note))
    }
}
