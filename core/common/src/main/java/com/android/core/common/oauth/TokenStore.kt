package com.android.core.common.oauth

/**
 * Where the OAuth tokens live, as the rest of the app sees it.
 *
 * [EncryptedTokenStore] is the only production implementation. The interface exists so the pieces
 * that reason *about* tokens — refresh coordination above all — can be exercised on the JVM, where
 * the AndroidKeyStore the real store depends on does not exist.
 */
interface TokenStore {

    /** The stored tokens, or null when the user is signed out or the ciphertext no longer opens. */
    suspend fun load(): OAuthTokens?

    /** Replaces whatever was stored. There is only ever one session on the device. */
    suspend fun save(tokens: OAuthTokens)

    /** Sign-out, and the only correct reaction to a refresh the server refuses. */
    suspend fun clear()
}
