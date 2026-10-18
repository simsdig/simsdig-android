package com.android.feature.profile.domain.usecase

import com.android.core.common.Resource
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.Flow

/** The account's Google and Apple links, or null when the school's server has no route for them yet. */
class GetLinkedAccountsUseCase(private val repository: AccountSecurityRepository) {
    operator fun invoke(): Flow<Resource<List<LinkedAccount>?>> = repository.getLinkedAccounts()
}
