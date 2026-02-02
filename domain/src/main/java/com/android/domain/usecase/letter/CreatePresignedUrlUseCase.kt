package com.android.domain.usecase.letter

import com.android.domain.common.Resource
import com.android.domain.model.letter.CreatePresigned
import com.android.domain.model.letter.Presigned
import com.android.domain.repository.LetterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class CreatePresignedUrlUseCase(
    private val repository: LetterRepository
) {
    operator fun invoke(reqPresigned: CreatePresigned): Flow<Resource<Presigned>> = flow {
        emit(Resource.Loading())
        val result = repository.createPresignedURl(reqPresigned)
        emit(result)
    }
}
