package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class GetCourseAssignmentsUseCase(private val repository: LmsRepository) {
    operator fun invoke(courseId: String) = repository.getCourseAssignments(courseId)
}
