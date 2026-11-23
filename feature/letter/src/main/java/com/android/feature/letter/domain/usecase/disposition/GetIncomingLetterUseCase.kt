package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.repository.DispositionRepository

class GetIncomingLetterUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(incomingLetterId: String): Resource<IncomingLetter> = repository.getIncomingLetter(incomingLetterId)
}
