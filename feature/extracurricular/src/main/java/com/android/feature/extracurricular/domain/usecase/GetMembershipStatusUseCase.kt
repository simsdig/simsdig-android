package com.android.feature.extracurricular.domain.usecase

import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetMembershipStatusUseCase(
    private val repository: ExtracurricularRepository,
) {
    operator fun invoke(id: String, userId: String): Flow<Resource<MemberStatus?>> = flow {
        emit(Resource.Loading())
        emit(repository.getMembershipStatus(id, userId))
    }
}
