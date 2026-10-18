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
 * Keamanan Akun (KB SG-A-6, rules 12 to 31). Every route is Core's own `/api/users/me/...` from SG-7
 * and SG-6, which take the OAuth access token. Better Auth's `/api/auth/...` equivalents refuse that
 * token (SG-2), so none of them is called from here.
 *
 * Adding a passkey and linking Google or Apple have no route: both run in the browser.
 */
interface AccountSecurityApiService {

    /** Every live session of the caller's account, the caller's own marked `current`. */
    @GET("api/users/me/sessions")
    suspend fun getSessions(): Response<ActiveSessionListResponse>

    /** 204 on success. Ending the caller's own session is allowed, but the app signs out instead. */
    @DELETE("api/users/me/sessions/{sessionId}")
    suspend fun revokeSession(@Path("sessionId") sessionId: String): Response<Unit>

    /** Ends every session but the caller's. Answers `{ revoked }`, which the app has no use for. */
    @DELETE("api/users/me/sessions")
    suspend fun revokeOtherSessions(): Response<Unit>

    @GET("api/users/me/passkeys")
    suspend fun getPasskeys(): Response<PasskeyListResponse>

    /** The server trims the name and bounds it at 1 to 50 characters. Answers the stored row. */
    @PATCH("api/users/me/passkeys/{passkeyId}")
    suspend fun renamePasskey(
        @Path("passkeyId") passkeyId: String,
        @Body body: RenamePasskeyRequest,
    ): Response<PasskeyResponse>

    /** 204 on success. */
    @DELETE("api/users/me/passkeys/{passkeyId}")
    suspend fun deletePasskey(@Path("passkeyId") passkeyId: String): Response<Unit>

    @GET("api/users/me/accounts")
    suspend fun getLinkedAccounts(): Response<LinkedAccountListResponse>

    /** Newest first by default. Paged, with `meta.total`. */
    @GET("api/users/me/login-history")
    suspend fun getLoginHistory(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
    ): Response<LoginHistoryListResponse>
}
