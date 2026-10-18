package com.android.feature.profile.domain.usecase

import com.android.core.common.Resource
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.Flow

/** Signs one other device out. The caller's own session is a sign-out, not this. */
class RevokeSessionUseCase(private val repository: AccountSecurityRepository) {
    operator fun invoke(sessionId: String): Flow<Resource<Unit>> = repository.revokeSession(sessionId)
}
