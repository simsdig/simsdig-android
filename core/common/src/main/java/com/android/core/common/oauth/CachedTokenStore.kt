package com.android.core.common.oauth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory copy in front of [EncryptedTokenStore], whose keystore decryption would otherwise run on every request.
 * Authoritative for reads only; writes go straight through so a refresh is on disk before the retry it enables.
 */
class CachedTokenStore(
    private val delegate: TokenStore,
) : TokenStore {

    private val mutex = Mutex()

    private var cached: Box? = null

    private class Box(val tokens: OAuthTokens?)

    override suspend fun load(): OAuthTokens? = mutex.withLock {
        cached?.let { return@withLock it.tokens }

        val loaded = delegate.load()
        cached = Box(loaded)
        loaded
    }

    override suspend fun save(tokens: OAuthTokens) = mutex.withLock {
        delegate.save(tokens)
        cached = Box(tokens)
    }

    override suspend fun clear() = mutex.withLock {
        delegate.clear()
        cached = Box(null)
    }
}
