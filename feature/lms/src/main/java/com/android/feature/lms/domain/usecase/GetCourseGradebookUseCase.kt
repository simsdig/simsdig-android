package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.TeacherLmsRepository

class GetCourseGradebookUseCase(private val repository: TeacherLmsRepository) {
    operator fun invoke(courseId: String) = repository.getCourseGradebook(courseId)
}
