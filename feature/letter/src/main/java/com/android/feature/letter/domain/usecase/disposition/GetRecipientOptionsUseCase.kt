package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.RecipientOptions
import com.android.feature.letter.domain.repository.DispositionRepository

class GetRecipientOptionsUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(search: String? = null): Resource<RecipientOptions> = repository.getRecipientOptions(search)
}
