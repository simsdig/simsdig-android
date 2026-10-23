package com.android.feature.profile.domain.repository

import com.android.core.common.Resource
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.LoginHistoryPage
import com.android.feature.profile.domain.model.Passkey
import kotlinx.coroutines.flow.Flow

/**
 * A 404 on the passkey and linked-account reads gives `Success(null)`, so the screen hides the section
 * instead of claiming none.
 */
interface AccountSecurityRepository {
    fun getSessions(): Flow<Resource<List<ActiveSession>>>

    fun revokeSession(sessionId: String): Flow<Resource<Unit>>

    fun revokeOtherSessions(): Flow<Resource<Unit>>

    fun getPasskeys(): Flow<Resource<List<Passkey>?>>

    fun renamePasskey(passkeyId: String, name: String): Flow<Resource<Passkey?>>

    fun deletePasskey(passkeyId: String): Flow<Resource<Unit>>

    fun getLinkedAccounts(): Flow<Resource<List<LinkedAccount>?>>

    fun getLoginHistory(page: Int, limit: Int): Flow<Resource<LoginHistoryPage>>
}
