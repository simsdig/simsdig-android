package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class StartQuizAttemptUseCase(private val repository: LmsRepository) {
    operator fun invoke(
        quizId: String,
        passcode: String? = null,
        reopenLast: Boolean = false,
        resumeOnly: Boolean = false,
    ) = repository.startOrResumeQuizAttempt(quizId, passcode, reopenLast, resumeOnly)
}
