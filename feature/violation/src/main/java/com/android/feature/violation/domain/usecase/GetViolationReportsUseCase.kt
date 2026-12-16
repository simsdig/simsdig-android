package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationReportFilter
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetViolationReportsUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(
        filter: ViolationReportFilter = ViolationReportFilter(),
        page: Int = 1,
        limit: Int = ViolationRules.DEFAULT_PAGE_SIZE
    ): Flow<Resource<ViolationPage<ViolationReport>>> = flow {
        emit(Resource.Loading())
        emit(repository.getReports(filter, page, limit))
    }
}
