package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.NewPointReduction
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class RecordPointReductionUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(studentId: String, reduction: NewPointReduction): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        emit(repository.recordReduction(studentId, reduction))
    }
}
