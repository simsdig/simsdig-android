package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.repository.CbtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Emits the full content of one exam for the pre-start detail screen, preceded by a
 * [Resource.Loading] tick so the screen can show its loading state.
 */
class GetExamDetailUseCase(
    private val repository: CbtRepository,
) {
    operator fun invoke(examId: String): Flow<Resource<ExamDetail>> = flow {
        emit(Resource.Loading())
        emit(repository.getExamDetail(examId))
    }
}
