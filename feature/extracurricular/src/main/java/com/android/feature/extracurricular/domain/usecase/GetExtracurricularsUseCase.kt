package com.android.feature.extracurricular.domain.usecase

import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetExtracurricularsUseCase(
    private val repository: ExtracurricularRepository,
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<List<Extracurricular>>> = flow {
        emit(Resource.Loading())
        emit(repository.getExtracurriculars(forceRefresh))
    }
}
