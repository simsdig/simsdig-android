package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.TeacherLmsRepository

class GetTeacherCoursesUseCase(private val repository: TeacherLmsRepository) {
    operator fun invoke() = repository.getCourses()
}
