package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.model.CourseLifecycleAction
import com.android.feature.lms.domain.repository.TeacherLmsRepository

class PerformCourseActionUseCase(private val repository: TeacherLmsRepository) {
    operator fun invoke(courseId: String, action: CourseLifecycleAction) =
        repository.performCourseAction(courseId, action)
}
