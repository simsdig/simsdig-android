package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.domain.repository.DispositionRepository

class DisposeLetterUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(
        incomingLetterId: String,
        nature: Nature?,
        recipient: DispositionRecipient,
        instruction: Instruction,
        note: String?,
        deadline: String?,
    ): Resource<Disposition> = repository.disposeLetter(incomingLetterId, nature, recipient, instruction, note, deadline)
}
