package com.android.core.common.schools

import com.android.core.common.Resource

class GetSchoolsUseCase(
    private val schoolDirectoryRepository: SchoolDirectoryRepository
) {
    suspend operator fun invoke(): Resource<List<School>> = schoolDirectoryRepository.getSchools()
}
