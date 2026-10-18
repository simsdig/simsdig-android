package com.android.feature.profile.domain.usecase

import com.android.core.common.Resource
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.Flow

/** Deletes one passkey. The password is never removed, so the account can still sign in. */
class DeletePasskeyUseCase(private val repository: AccountSecurityRepository) {
    operator fun invoke(passkeyId: String): Flow<Resource<Unit>> = repository.deletePasskey(passkeyId)
}
