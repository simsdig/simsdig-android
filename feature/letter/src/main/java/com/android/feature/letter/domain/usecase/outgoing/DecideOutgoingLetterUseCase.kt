package com.android.feature.letter.domain.usecase.outgoing

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.outgoing.DecisionAction
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.repository.OutgoingLetterRepository

class DecideOutgoingLetterUseCase(
    private val repository: OutgoingLetterRepository
) {
    suspend operator fun invoke(outgoingLetterId: String, action: DecisionAction): Resource<OutgoingLetterDetail?> = repository.decide(outgoingLetterId, action)
}
