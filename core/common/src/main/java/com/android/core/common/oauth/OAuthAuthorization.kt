package com.android.core.common.oauth

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** What came back on the callback link the browser sent the user to. */
sealed interface CallbackResult {

    /** The one-time authorization code, ready to be exchanged for tokens. */
    data class Code(val code: String) : CallbackResult

    /** The server refused, or the user backed out. `error` is the OAuth code, e.g. `access_denied`. */
    data class Denied(val error: String, val description: String?) : CallbackResult

    /**
     * The `state` did not match the one this app sent. Someone else's callback, a replay, or a
     * stale link from an earlier attempt. Dropped without being exchanged.
     */
    data object Mismatch : CallbackResult

    /** Not a callback link at all — an ordinary deep link, or a launch with no data. */
    data object NotACallback : CallbackResult
}

/**
 * Builds the authorization request and reads what the browser hands back.
 *
 * Kept free of `android.net.Uri` on purpose. That class is a stub on the JVM unit-test classpath
 * that silently answers null for every query parameter, so a parser written against it cannot be
 * tested here at all — and this parser is the boundary where an attacker-supplied link arrives.
 */
object OAuthAuthorization {

    /**
     * Fixed and identical on every school instance, because the school list on the central host
     * carries no per-school client id. The school only decides *where* the request goes.
     */
    const val CLIENT_ID = "android"

    /**
     * One verified https host for every school. A callback on the school domain would put one host
     * per school in the manifest and turn every new school into an app release.
     */
    const val REDIRECT_URI = "https://simsdig.janjianaja.net/callback"

    /**
     * `offline_access` is not optional: the server mints no refresh token without it, and a login
     * that cannot refresh would strand the user at the sign-in screen an hour later.
     */
    const val SCOPE = "openid profile offline_access"

    private const val RESPONSE_TYPE = "code"

    /**
     * The URL to open in the browser. Null when [authorizationEndpoint] is not a usable http(s)
     * URL, which is the only way this can fail; the caller reports that as a broken discovery
     * document rather than opening a browser at nothing.
     */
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

    /**
     * Reads a callback link.
     *
     * [expectedState] is compared before anything else is believed, and an `error` that arrives
     * with the wrong state is discarded too: a forged callback carrying `access_denied` would
     * otherwise be able to abort a real sign-in. Only [CallbackResult.Code] leads anywhere, and it
     * carries a code that is useless without the verifier this device kept to itself.
     */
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

        // A callback with neither code nor error is not a callback; treating it as one would let an
        // empty link clear a sign-in that is still in flight.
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
