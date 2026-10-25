package com.android.core.common.oauth

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

sealed interface CallbackResult {

    data class Code(val code: String) : CallbackResult

    data class Denied(val error: String, val description: String?) : CallbackResult

    data object Mismatch : CallbackResult

    data object NotACallback : CallbackResult
}

object OAuthAuthorization {

    /** Fixed on every school instance: the school list carries no per-school client id. */
    const val CLIENT_ID = "android"

    const val REDIRECT_URI = "https://simsdig.janjianaja.net/callback"

    const val SCOPE = "openid profile offline_access"

    private const val RESPONSE_TYPE = "code"

    fun authorizeUrl(
        authorizationEndpoint: String,
        pkce: PkceChallenge,
        state: String,
        clientId: String = CLIENT_ID,
        redirectUri: String = REDIRECT_URI,
        scope: String = SCOPE,
    ): String? {
        val endpoint: HttpUrl = authorizationEndpoint.toHttpUrlOrNull() ?: return null

        return endpoint.newBuilder()
            .addQueryParameter("response_type", RESPONSE_TYPE)
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("redirect_uri", redirectUri)
            .addQueryParameter("scope", scope)
            .addQueryParameter("state", state)
            .addQueryParameter("code_challenge", pkce.challenge)
            .addQueryParameter("code_challenge_method", pkce.method)
            .build()
            .toString()
    }

    /** Compares [expectedState] before believing anything, `error` included: a forged `access_denied` could otherwise abort a real sign-in. */
    fun parseCallback(
        uri: String?,
        expectedState: String,
        redirectUri: String = REDIRECT_URI,
    ): CallbackResult {
        val callback = uri?.toHttpUrlOrNull() ?: return CallbackResult.NotACallback

        val expected = redirectUri.toHttpUrlOrNull() ?: return CallbackResult.NotACallback
        val isOurCallback = callback.scheme == expected.scheme &&
            callback.host == expected.host &&
            callback.encodedPath == expected.encodedPath
        if (!isOurCallback) return CallbackResult.NotACallback

        val code = callback.queryParameter("code")
        val error = callback.queryParameter("error")
        if (code == null && error == null) return CallbackResult.NotACallback

        if (callback.queryParameter("state") != expectedState) return CallbackResult.Mismatch

        return when {
            error != null -> CallbackResult.Denied(
                error = error,
                description = callback.queryParameter("error_description"),
            )

            else -> CallbackResult.Code(code!!)
        }
    }
}
