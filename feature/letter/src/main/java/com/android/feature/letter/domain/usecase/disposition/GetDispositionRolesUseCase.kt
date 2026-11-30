package com.android.feature.letter.domain.usecase.disposition

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionRoles
import com.android.feature.letter.domain.repository.DispositionRepository

class GetDispositionRolesUseCase(
    private val repository: DispositionRepository
) {
    suspend operator fun invoke(): Resource<DispositionRoles> = repository.getRoles()
}
