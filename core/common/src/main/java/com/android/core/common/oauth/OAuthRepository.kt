package com.android.core.common.oauth

import com.android.core.common.Resource

/**
 * The school's half of the OAuth2 flow: what its endpoints are, and the two exchanges that run
 * against them (SG-4).
 *
 * Every call names the school's `baseUrl` explicitly instead of reading the selected one. A sign-in
 * happens before there is a session to read it from, and a refresh happens on an OkHttp worker
 * thread with no screen behind it — passing it in is what keeps both honest about which server they
 * are talking to.
 */
interface OAuthRepository {

    /** The endpoints [baseUrl] publishes, read once per process and then remembered. */
    suspend fun endpoints(baseUrl: String): Resource<OAuthEndpoints>

    /** Trades the one-time code and its PKCE verifier for a token pair. */
    suspend fun exchangeCode(baseUrl: String, code: String, codeVerifier: String): Resource<OAuthTokens>

    /** Trades a refresh token for a new pair. Never throws — a failure is an outcome. */
    suspend fun refresh(baseUrl: String, refreshToken: String): RefreshOutcome

    /**
     * Hands the refresh token back at sign-out, which also ends the app's session row on the
     * server. Best effort by design: the device is signed out either way, so a network failure here
     * must not keep the user on a screen they asked to leave.
     */
    suspend fun revoke(baseUrl: String, refreshToken: String)
}
