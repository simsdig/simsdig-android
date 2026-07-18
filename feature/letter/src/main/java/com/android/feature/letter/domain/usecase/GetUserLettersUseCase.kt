package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.repository.LetterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GetUserLettersUseCase(
    private val letterRepository: LetterRepository
) {
    operator fun invoke(forceRefresh: Boolean = false): Flow<Resource<List<Letter>>> = flow {
        emit(Resource.Loading())
        val result = letterRepository.getUserLetters(forceRefresh)
        emit(result)
    }
}
