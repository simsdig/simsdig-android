package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.RequestDecision
import com.android.feature.letter.domain.repository.LetterRepository

class DecideLetterRequestUseCase(
    private val repository: LetterRepository
) {
    suspend operator fun invoke(letterId: String, decision: RequestDecision): Resource<Unit> =
        repository.decideRequest(letterId, decision)
}
