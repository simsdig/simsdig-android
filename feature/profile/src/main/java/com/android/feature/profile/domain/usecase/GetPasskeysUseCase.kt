package com.android.feature.profile.domain.usecase

import com.android.core.common.Resource
import com.android.feature.profile.domain.model.Passkey
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.Flow

/** The account's passkeys, or null when the school's server has no passkey route yet. */
class GetPasskeysUseCase(private val repository: AccountSecurityRepository) {
    operator fun invoke(): Flow<Resource<List<Passkey>?>> = repository.getPasskeys()
}
