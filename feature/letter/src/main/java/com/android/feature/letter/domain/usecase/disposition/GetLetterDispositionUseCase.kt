package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionView
import com.android.feature.letter.domain.repository.DispositionRepository

class GetLetterDispositionUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(incomingLetterId: String): Resource<DispositionView> = repository.getLetterDisposition(incomingLetterId)
}
