package com.android.domain.usecase.letter

import com.android.domain.common.Resource
import com.android.domain.model.letter.LetterDetail
import com.android.domain.repository.LetterRepository

class GetLetterDetailUseCase(
    private val letterRepository: LetterRepository
) {
    suspend operator fun invoke(letterId: String): Resource<LetterDetail> {
        return letterRepository.getLetterDetail(letterId)
    }
}
