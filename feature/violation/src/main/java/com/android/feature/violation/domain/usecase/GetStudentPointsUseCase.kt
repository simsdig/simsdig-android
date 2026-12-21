package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.domain.model.StudentPointsFilter
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetStudentPointsUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(
        filter: StudentPointsFilter = StudentPointsFilter(),
        page: Int = 1,
        limit: Int = ViolationRules.DEFAULT_PAGE_SIZE
    ): Flow<Resource<ViolationPage<StudentPoints>>> = flow {
        emit(Resource.Loading())
        emit(repository.getStudentPoints(filter, page, limit))
    }
}
