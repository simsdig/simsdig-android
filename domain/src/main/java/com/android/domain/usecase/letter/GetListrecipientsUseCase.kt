package com.android.domain.usecase.letter

import com.android.domain.common.Resource
import com.android.domain.model.letter.ListRecipients
import com.android.domain.repository.LetterRepository

class GetListrecipientsUseCase(
    private val letterRepository: LetterRepository
) {
    suspend operator fun invoke(): Resource<List<ListRecipients>> {
        return letterRepository.getListRecipients()
    }
}