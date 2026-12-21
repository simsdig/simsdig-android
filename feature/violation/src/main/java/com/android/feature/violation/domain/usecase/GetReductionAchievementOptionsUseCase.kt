package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.AchievementOption
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetReductionAchievementOptionsUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(studentId: String): Flow<Resource<List<AchievementOption>>> = flow {
        emit(Resource.Loading())
        emit(repository.getAchievementOptions(studentId))
    }
}
