package com.android.feature.classroster.domain.usecase

import com.android.feature.classroster.domain.repository.ClassRosterRepository

class MoveStudentsUseCase(private val repository: ClassRosterRepository) {
    operator fun invoke(classId: String, targetClassId: String, studentIds: List<String>) =
        repository.moveStudents(classId, targetClassId, studentIds)
}
