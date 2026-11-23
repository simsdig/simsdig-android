package com.android.feature.letter.domain.usecase.outgoing

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.ReviewAction
import com.android.feature.letter.domain.repository.OutgoingLetterRepository

class ReviewOutgoingLetterUseCase(
    private val repository: OutgoingLetterRepository
) {
    suspend operator fun invoke(outgoingLetterId: String, action: ReviewAction): Resource<OutgoingLetterDetail?> = repository.review(outgoingLetterId, action)
}
