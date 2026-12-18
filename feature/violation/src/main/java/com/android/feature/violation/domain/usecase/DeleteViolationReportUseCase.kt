package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class DeleteViolationReportUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(violationId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        emit(repository.deleteReport(violationId))
    }
}
