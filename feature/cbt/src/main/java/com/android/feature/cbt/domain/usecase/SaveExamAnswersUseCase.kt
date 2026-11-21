package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.repository.CbtRepository

class SaveExamAnswersUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(
        attemptId: String,
        answers: Map<String, AnswerResponse>,
    ): Resource<Set<String>> = repository.saveExamAnswers(attemptId, answers)
}
