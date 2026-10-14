package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

/** Resumes the open attempt when there is one; only starts a new one otherwise. */
class StartQuizAttemptUseCase(private val repository: LmsRepository) {
    operator fun invoke(quizId: String, passcode: String? = null) =
        repository.startOrResumeQuizAttempt(quizId, passcode)
}
