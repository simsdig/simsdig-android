package com.android.feature.violation.domain.usecase

import com.android.core.common.Resource
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.repository.ViolationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class SearchViolationStudentsUseCase(
    private val repository: ViolationRepository
) {
    operator fun invoke(search: String? = null): Flow<Resource<List<StudentOption>>> = flow {
        emit(Resource.Loading())
        emit(repository.searchStudents(search))
    }
}
