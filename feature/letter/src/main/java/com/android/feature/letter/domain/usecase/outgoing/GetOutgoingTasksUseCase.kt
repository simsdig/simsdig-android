package com.android.feature.letter.domain.usecase.outgoing

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.LetterPage
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterListItem
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.repository.OutgoingLetterRepository

class GetOutgoingTasksUseCase(
    private val repository: OutgoingLetterRepository
) {
    suspend operator fun invoke(status: OutgoingLetterStatus, page: Int = 1): Resource<LetterPage<OutgoingLetterListItem>> = repository.getTasks(status, page)
}
