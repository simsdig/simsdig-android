package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.repository.CbtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Emits the current student's exam roster, preceded by a [Resource.Loading] tick so the screen can
 * show its loading state.
 */
class GetMyExamsUseCase(
    private val repository: CbtRepository,
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<List<Exam>>> = flow {
        emit(Resource.Loading())
        emit(repository.getMyExams(forceRefresh = forceRefresh))
    }
}
