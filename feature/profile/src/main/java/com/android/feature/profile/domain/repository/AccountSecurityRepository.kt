package com.android.feature.profile.domain.repository

import com.android.core.common.Resource
import com.android.feature.profile.domain.model.ActiveSession
import com.android.feature.profile.domain.model.LinkedAccount
import com.android.feature.profile.domain.model.LoginHistoryPage
import com.android.feature.profile.domain.model.Passkey
import kotlinx.coroutines.flow.Flow

/**
 * Keamanan Akun. The passkey and linked-account reads answer `Success(null)` when the school's
 * server does not serve the route yet (404), so the screen can hide that section instead of
 * claiming the account has none.
 */
interface AccountSecurityRepository {
    fun getSessions(): Flow<Resource<List<ActiveSession>>>

    fun revokeSession(sessionId: String): Flow<Resource<Unit>>

    fun revokeOtherSessions(): Flow<Resource<Unit>>

    fun getPasskeys(): Flow<Resource<List<Passkey>?>>

    /** The stored row, or null when the server saved the name but sent no row the app can read. */
    fun renamePasskey(passkeyId: String, name: String): Flow<Resource<Passkey?>>

    fun deletePasskey(passkeyId: String): Flow<Resource<Unit>>

    fun getLinkedAccounts(): Flow<Resource<List<LinkedAccount>?>>

    fun getLoginHistory(page: Int, limit: Int): Flow<Resource<LoginHistoryPage>>
}
