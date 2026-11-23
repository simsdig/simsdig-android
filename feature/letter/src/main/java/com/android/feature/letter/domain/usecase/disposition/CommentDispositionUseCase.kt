package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.repository.DispositionRepository

class CommentDispositionUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(dispositionId: String, body: String): Resource<Disposition> = repository.commentDisposition(dispositionId, body)
}
