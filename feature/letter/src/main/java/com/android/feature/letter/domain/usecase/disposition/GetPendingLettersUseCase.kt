package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.repository.DispositionRepository

class GetPendingLettersUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(page: Int = 1): Resource<DispositionPage<IncomingLetter>> = repository.getPendingLetters(page)
}
