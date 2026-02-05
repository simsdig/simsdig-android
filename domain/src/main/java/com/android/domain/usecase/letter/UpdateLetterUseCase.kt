package com.android.domain.usecase.letter

import com.android.domain.common.Resource
import com.android.domain.model.letter.CreateLetter
import com.android.domain.model.letter.Letter
import com.android.domain.model.letter.LetterActions
import com.android.domain.repository.LetterRepository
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
