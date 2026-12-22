package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Success with null means the account is not a student, so there is no total to show. */
class GetOwnViolationPointsUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(): Flow<Resource<OwnViolationPoints?>> = flow {
        emit(Resource.Loading())
        emit(repository.getOwnPoints())
    }
}
