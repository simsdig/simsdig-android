package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.ListRecipients
import com.android.feature.letter.domain.repository.LetterRepository

class GetListrecipientsUseCase(
    private val letterRepository: LetterRepository
) {
    suspend operator fun invoke(
        search: String? = null,
        letterType: LetterType? = null
    ): Resource<List<ListRecipients>> {
        return letterRepository.getListRecipients(search, letterType)
    }
}
