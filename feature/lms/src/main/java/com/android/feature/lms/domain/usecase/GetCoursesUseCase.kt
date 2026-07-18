package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class GetCoursesUseCase(private val repository: LmsRepository) {
    operator fun invoke() = repository.getCourses()
}
