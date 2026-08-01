package com.android.feature.extracurricular.domain.usecase

import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.ExtracurricularMembership
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Every club the signed-in student has applied to, so the list can badge its cards. */
class GetMyMembershipsUseCase(
    private val repository: ExtracurricularRepository,
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<List<ExtracurricularMembership>>> = flow {
        emit(Resource.Loading())
        emit(repository.getMyMemberships(forceRefresh))
    }
}
