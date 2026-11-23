package com.android.feature.letter.domain.usecase.outgoing

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.repository.OutgoingLetterRepository

class GetOutgoingLetterUseCase(
    private val repository: OutgoingLetterRepository
) {
    suspend operator fun invoke(outgoingLetterId: String): Resource<OutgoingLetterDetail> = repository.getOutgoingLetter(outgoingLetterId)
}
