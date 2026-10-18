package com.android.feature.profile.domain.usecase

import com.android.core.common.Resource
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.Flow

/** Signs out every device but this one. */
class RevokeOtherSessionsUseCase(private val repository: AccountSecurityRepository) {
    operator fun invoke(): Flow<Resource<Unit>> = repository.revokeOtherSessions()
}
