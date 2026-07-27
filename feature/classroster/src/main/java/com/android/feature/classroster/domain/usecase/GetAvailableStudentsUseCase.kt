package com.android.feature.classroster.domain.usecase

import com.android.feature.classroster.domain.repository.ClassRosterRepository

class GetAvailableStudentsUseCase(private val repository: ClassRosterRepository) {
    operator fun invoke(classId: String, search: String? = null) = repository.getAvailableStudents(classId, search)
}
