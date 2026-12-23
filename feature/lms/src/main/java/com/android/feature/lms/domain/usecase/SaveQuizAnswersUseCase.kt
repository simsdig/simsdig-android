package com.android.feature.lms.domain.usecase

import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.domain.repository.LmsRepository

class SaveQuizAnswersUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
        flagged: Set<String>,
        singleDevice: Boolean,
    ): Resource<Set<String>> = repository.saveQuizAnswers(attemptId, answers, flagged, singleDevice)
}
