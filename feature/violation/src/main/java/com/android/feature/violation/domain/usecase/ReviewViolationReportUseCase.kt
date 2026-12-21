package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.ViolationReview
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class ReviewViolationReportUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(violationId: String, review: ViolationReview): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        emit(repository.reviewReport(violationId, review))
    }
}
