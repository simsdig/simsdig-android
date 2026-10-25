package com.android.core.common.oauth

import com.android.core.common.Resource

/** Every call names the school's `baseUrl`: sign-in has no session to read it from and a refresh runs on an OkHttp worker thread. */
interface OAuthRepository {

    suspend fun endpoints(baseUrl: String): Resource<OAuthEndpoints>

    suspend fun exchangeCode(baseUrl: String, code: String, codeVerifier: String): Resource<OAuthTokens>

    /** Trades a refresh token for a new pair. Never throws; a failure is an outcome. */
    suspend fun refresh(baseUrl: String, refreshToken: String): RefreshOutcome

    /** Hands the refresh token back at sign-out. Best effort: the device is signed out whatever the network did. */
    suspend fun revoke(baseUrl: String, refreshToken: String)
}
