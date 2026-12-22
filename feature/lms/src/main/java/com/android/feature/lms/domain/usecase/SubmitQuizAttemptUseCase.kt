package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class SubmitQuizAttemptUseCase(private val repository: LmsRepository) {
    operator fun invoke(attemptId: String, singleDevice: Boolean) =
        repository.submitQuizAttempt(attemptId, singleDevice)
}
