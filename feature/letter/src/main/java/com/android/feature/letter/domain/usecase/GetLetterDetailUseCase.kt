package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.repository.LetterRepository

class GetLetterDetailUseCase(
    private val letterRepository: LetterRepository
) {
    suspend operator fun invoke(letterId: String): Resource<LetterDetail> {
        return letterRepository.getLetterDetail(letterId)
    }
}
