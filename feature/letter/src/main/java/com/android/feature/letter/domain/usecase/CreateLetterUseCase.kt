package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.repository.LetterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class CreateLetterUseCase(
    private val letterRepository: LetterRepository
) {
    operator fun invoke(reqLetter: CreateLetter): Flow<Resource<Letter>> = flow {
        emit(Resource.Loading())
        val result = letterRepository.createLetter(reqLetter)
        emit(result)
    }
}
