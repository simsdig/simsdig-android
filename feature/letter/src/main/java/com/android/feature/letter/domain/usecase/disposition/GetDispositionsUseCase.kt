package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionListItem
import com.android.feature.letter.domain.model.disposition.DispositionListView
import com.android.feature.letter.domain.model.LetterPage
import com.android.feature.letter.domain.repository.DispositionRepository

class GetDispositionsUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(view: DispositionListView, overdueOnly: Boolean = false, page: Int = 1): Resource<LetterPage<DispositionListItem>> = repository.getDispositions(view, overdueOnly, page)
}
