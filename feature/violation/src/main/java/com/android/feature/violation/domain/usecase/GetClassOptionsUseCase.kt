package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.ClassOption
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetClassOptionsUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(): Flow<Resource<List<ClassOption>>> = flow {
        emit(Resource.Loading())
        emit(repository.getClassOptions())
    }
}
