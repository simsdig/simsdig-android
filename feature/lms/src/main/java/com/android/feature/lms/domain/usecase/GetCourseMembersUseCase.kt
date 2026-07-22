package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.TeacherLmsRepository

class GetCourseMembersUseCase(private val repository: TeacherLmsRepository) {
    operator fun invoke(courseId: String) = repository.getCourseMembers(courseId)
}
