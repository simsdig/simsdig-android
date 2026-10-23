package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.repository.CbtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetMyExamsUseCase(
    private val repository: CbtRepository,
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<List<Exam>>> = flow {
        emit(Resource.Loading())
        emit(repository.getMyExams(forceRefresh = forceRefresh))
    }
}
