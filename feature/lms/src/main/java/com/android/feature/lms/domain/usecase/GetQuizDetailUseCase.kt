package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class GetQuizDetailUseCase(private val repository: LmsRepository) {
    operator fun invoke(quizId: String) = repository.getQuizDetail(quizId)
}
