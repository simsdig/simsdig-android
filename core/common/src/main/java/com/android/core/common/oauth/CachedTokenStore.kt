package com.android.core.common.oauth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps the token pair in memory in front of [EncryptedTokenStore].
 *
 * Every authenticated request reads the access token, and the store underneath opens a file, asks
 * the AndroidKeyStore for a key and runs an AES-GCM decryption to answer. Doing that per request
 * puts a disk read and a crypto operation on the critical path of every screen in the app, on a
 * thread OkHttp is waiting on.
 *
 * The copy is authoritative for reads only. Writes go straight through, so a refresh is on disk
 * before the retry it enables leaves the device — and the file, not this object, is what a relaunch
 * reads. There is one process and one session, so there is nothing to invalidate it against.
 */
class CachedTokenStore(
    private val delegate: TokenStore,
) : TokenStore {

    private val mutex = Mutex()

    /**
     * Null means "not read yet", which is not the same as "signed out" — that is a present box
     * holding null. Without the distinction every request on a signed-out device would re-open the
     * file to be told the same thing.
     */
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
