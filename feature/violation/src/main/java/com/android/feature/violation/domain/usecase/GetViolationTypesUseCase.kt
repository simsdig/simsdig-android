package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.ViolationType
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Active types only: Core refuses a report on an inactive one with E-540004. */
class GetViolationTypesUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(): Flow<Resource<List<ViolationType>>> = flow {
        emit(Resource.Loading())
        emit(repository.getActiveTypes())
    }
}
