package com.android.feature.profile.domain.usecase

import com.android.core.common.Resource
import com.android.feature.profile.domain.model.LoginHistoryPage
import com.android.feature.profile.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.Flow

/** One page of the account's own successful sign-ins, newest first. */
class GetLoginHistoryUseCase(private val repository: AccountSecurityRepository) {
    operator fun invoke(page: Int, limit: Int): Flow<Resource<LoginHistoryPage>> = repository.getLoginHistory(page, limit)
}
