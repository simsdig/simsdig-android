package com.android.feature.classroster.domain.usecase

import com.android.feature.classroster.domain.repository.ClassRosterRepository

class GetClassDetailUseCase(private val repository: ClassRosterRepository) {
    operator fun invoke(classId: String) = repository.getClassDetail(classId)
}
