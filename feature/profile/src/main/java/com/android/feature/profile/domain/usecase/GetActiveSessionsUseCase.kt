package com.android.feature.profile.domain.usecase

import com.android.core.common.Resource
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.Flow

/** Every device the account is signed in on, the caller's own marked. */
class GetActiveSessionsUseCase(private val repository: AccountSecurityRepository) {
    operator fun invoke(): Flow<Resource<List<ActiveSession>>> = repository.getSessions()
}
