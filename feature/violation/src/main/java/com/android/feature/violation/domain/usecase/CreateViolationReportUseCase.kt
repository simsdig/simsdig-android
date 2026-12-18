package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class CreateViolationReportUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(report: CreateViolationReport): Flow<Resource<ViolationReport>> = flow {
        emit(Resource.Loading())
        emit(repository.createReport(report))
    }
}
