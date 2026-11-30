package com.android.feature.letter.domain.usecase.outgoing

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.outgoing.SharedDocument
import com.android.feature.letter.domain.repository.OutgoingLetterRepository

class GetSharedDocumentsUseCase(
    private val repository: OutgoingLetterRepository
) {
    suspend operator fun invoke(page: Int = 1): Resource<DispositionPage<SharedDocument>> = repository.getSharedLetters(page)
}
