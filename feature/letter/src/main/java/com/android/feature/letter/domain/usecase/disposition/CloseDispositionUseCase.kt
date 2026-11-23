package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.repository.DispositionRepository

class CloseDispositionUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(dispositionId: String, close: CloseDisposition): Resource<Disposition> = repository.closeDisposition(dispositionId, close)
}
