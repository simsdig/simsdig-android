package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamAttemptSubmitResult
import com.android.feature.cbt.domain.repository.CbtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Finalizes an IN_PROGRESS attempt (AND-50), preceded by a [Resource.Loading] tick like the other
 * use cases. Emits no body of its own — the server grades whatever answers autosave already stored.
 */
class SubmitExamAttemptUseCase(
    private val repository: CbtRepository,
) {
    operator fun invoke(attemptId: String): Flow<Resource<ExamAttemptSubmitResult>> = flow {
        emit(Resource.Loading())
        emit(repository.submitExamAttempt(attemptId))
    }
}
