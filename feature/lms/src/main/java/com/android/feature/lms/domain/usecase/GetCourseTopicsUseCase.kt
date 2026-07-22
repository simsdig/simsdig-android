package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class GetCourseTopicsUseCase(private val repository: LmsRepository) {
    operator fun invoke(courseId: String) = repository.getCourseTopics(courseId)
}
