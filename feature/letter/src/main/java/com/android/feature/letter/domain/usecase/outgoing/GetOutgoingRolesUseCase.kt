package com.android.feature.letter.domain.usecase.outgoing

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.domain.repository.OutgoingLetterRepository

class GetOutgoingRolesUseCase(
    private val repository: OutgoingLetterRepository
) {
    suspend operator fun invoke(): Resource<OutgoingRoles> = repository.getRoles()
}
