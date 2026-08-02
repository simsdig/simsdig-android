package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class GetQuizAttemptUseCase(private val repository: LmsRepository) {
    operator fun invoke(attemptId: String) = repository.getQuizAttempt(attemptId)
}
