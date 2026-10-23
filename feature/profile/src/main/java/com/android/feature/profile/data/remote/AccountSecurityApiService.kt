package com.android.feature.profile.data.remote

import com.android.feature.profile.data.remote.dto.ActiveSessionListResponse
import com.android.feature.profile.data.remote.dto.LinkedAccountListResponse
import com.android.feature.profile.data.remote.dto.LoginHistoryListResponse
import com.android.feature.profile.data.remote.dto.PasskeyListResponse
import com.android.feature.profile.data.remote.dto.PasskeyResponse
import com.android.feature.profile.data.remote.dto.RenamePasskeyRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Core's `/api/users/me/...` routes take the OAuth token; Better Auth's `/api/auth/...` equivalents
 * refuse it (SG-2).
 */
interface AccountSecurityApiService {

    @GET("api/users/me/sessions")
    suspend fun getSessions(): Response<ActiveSessionListResponse>

    @DELETE("api/users/me/sessions/{sessionId}")
    suspend fun revokeSession(@Path("sessionId") sessionId: String): Response<Unit>

    @DELETE("api/users/me/sessions")
    suspend fun revokeOtherSessions(): Response<Unit>

    @GET("api/users/me/passkeys")
    suspend fun getPasskeys(): Response<PasskeyListResponse>

    @PATCH("api/users/me/passkeys/{passkeyId}")
    suspend fun renamePasskey(
        @Path("passkeyId") passkeyId: String,
        @Body body: RenamePasskeyRequest,
    ): Response<PasskeyResponse>

    @DELETE("api/users/me/passkeys/{passkeyId}")
    suspend fun deletePasskey(@Path("passkeyId") passkeyId: String): Response<Unit>

    @GET("api/users/me/accounts")
    suspend fun getLinkedAccounts(): Response<LinkedAccountListResponse>

    @GET("api/users/me/login-history")
    suspend fun getLoginHistory(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
    ): Response<LoginHistoryListResponse>
}
