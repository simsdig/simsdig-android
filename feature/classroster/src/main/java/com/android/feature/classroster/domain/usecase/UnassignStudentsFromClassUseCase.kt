package com.android.feature.classroster.domain.usecase

import com.android.feature.classroster.domain.repository.ClassRosterRepository

class UnassignStudentsFromClassUseCase(private val repository: ClassRosterRepository) {
    operator fun invoke(classId: String, studentIds: List<String>) = repository.unassignStudents(classId, studentIds)
}
