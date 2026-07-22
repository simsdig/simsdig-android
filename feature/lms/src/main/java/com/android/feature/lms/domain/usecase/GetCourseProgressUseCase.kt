package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.TeacherLmsRepository

class GetCourseProgressUseCase(private val repository: TeacherLmsRepository) {
    operator fun invoke(courseId: String) = repository.getCourseProgress(courseId)
}
