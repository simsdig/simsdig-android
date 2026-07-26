package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.TeacherLmsRepository

class UpdateCourseUseCase(private val repository: TeacherLmsRepository) {
    operator fun invoke(courseId: String, description: String?, coverImage: String?) =
        repository.updateCourse(courseId, description, coverImage)
}
