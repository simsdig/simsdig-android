package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.repository.LetterRepository

class GetLetterApprovalsUseCase(
    private val repository: LetterRepository
) {
    suspend operator fun invoke(page: Int = 1): Resource<DispositionPage<Letter>> = repository.getApprovals(page)
}
