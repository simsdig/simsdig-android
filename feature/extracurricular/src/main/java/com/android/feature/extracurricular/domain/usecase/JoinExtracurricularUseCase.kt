package com.android.feature.extracurricular.domain.usecase

import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class JoinExtracurricularUseCase(
    private val repository: ExtracurricularRepository,
) {
    operator fun invoke(id: String): Flow<Resource<JoinOutcome>> = flow {
        emit(Resource.Loading())
        emit(repository.join(id))
    }
}
