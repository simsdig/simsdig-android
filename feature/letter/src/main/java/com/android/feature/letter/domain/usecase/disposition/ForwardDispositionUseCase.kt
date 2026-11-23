package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.repository.DispositionRepository

class ForwardDispositionUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(dispositionId: String, recipient: DispositionRecipient, instruction: Instruction, note: String?): Resource<Disposition> = repository.forwardDisposition(dispositionId, recipient, instruction, note)
}
