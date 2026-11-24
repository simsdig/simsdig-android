package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.domain.repository.LetterRepository

/**
 * The types a request can be filed under: inactive types are dropped, the server's order is kept.
 * REVIEW types (Surat Tugas, Rekomendasi, Lainnya) stay: they are filed by letterTypeId with a file attached.
 */
class GetRequestTypesUseCase(
    private val repository: LetterRepository
) {
    suspend operator fun invoke(): Resource<List<RequestType>> {
        val result = repository.getRequestTypes()
        val types = result.data ?: return result
        return Resource.Success(types.filter { it.isActive })
    }
}
