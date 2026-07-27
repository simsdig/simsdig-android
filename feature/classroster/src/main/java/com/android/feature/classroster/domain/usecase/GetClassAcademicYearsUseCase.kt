package com.android.feature.classroster.domain.usecase

import com.android.feature.classroster.domain.repository.ClassRosterRepository

class GetClassAcademicYearsUseCase(private val repository: ClassRosterRepository) {
    operator fun invoke() = repository.getAcademicYears()
}
