package com.android.domain.usecase.letter

import com.android.domain.common.Resource
import com.android.domain.model.letter.Letter
import com.android.domain.repository.LetterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetUserLettersUseCase(
    private val letterRepository: LetterRepository
) {
    operator fun invoke(): Flow<Resource<List<Letter>>> = flow {
        emit(Resource.Loading())
        val result = letterRepository.getUserLetters()
        emit(result)
    }
}
