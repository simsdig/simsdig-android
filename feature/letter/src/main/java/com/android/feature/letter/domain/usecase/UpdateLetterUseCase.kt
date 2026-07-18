package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.repository.LetterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class UpdateLetterUseCase(
    private val letterRepository: LetterRepository
) {
    operator fun invoke(letterId: String, reqLetter: LetterActions): Flow<Resource<Letter>> = flow {
        emit(Resource.Loading())
        val result = letterRepository.updateLetter(letterId, reqLetter)
        emit(result)
    }
}
