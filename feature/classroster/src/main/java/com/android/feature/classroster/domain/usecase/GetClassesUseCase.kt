package com.android.feature.classroster.domain.usecase

import com.android.feature.classroster.domain.repository.ClassRosterRepository

class GetClassesUseCase(private val repository: ClassRosterRepository) {
    operator fun invoke(search: String? = null, academicYear: String? = null, grade: Int? = null) =
        repository.getClasses(search, academicYear, grade)
}
