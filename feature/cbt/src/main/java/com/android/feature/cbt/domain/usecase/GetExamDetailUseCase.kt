package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.repository.CbtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetExamDetailUseCase(
    private val repository: CbtRepository,
) {
    operator fun invoke(examId: String): Flow<Resource<ExamDetail>> = flow {
        emit(Resource.Loading())
        emit(repository.getExamDetail(examId))
    }
}
