package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamAttemptDetail
import com.android.feature.cbt.domain.repository.CbtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Loads the exam-taking runner's questions and saved-so-far answers, preceded by a
 * [Resource.Loading] tick so the screen can show its loading state.
 */
class GetExamAttemptUseCase(
    private val repository: CbtRepository,
) {
    operator fun invoke(attemptId: String): Flow<Resource<ExamAttemptDetail>> = flow {
        emit(Resource.Loading())
        emit(repository.getExamAttempt(attemptId))
    }
}
