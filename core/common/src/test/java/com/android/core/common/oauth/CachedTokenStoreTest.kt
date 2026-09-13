package com.android.core.common.oauth

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Every authenticated request reads the access token, and the store underneath opens a file, asks
 * the AndroidKeyStore for a key and runs a decryption to answer. This is what keeps that off the
 * critical path of every screen — without letting a write live only in memory, where a relaunch
 * would not find the pair a refresh had just bought.
 */
class CachedTokenStoreTest {

    private class CountingStore : TokenStore {
        var stored: OAuthTokens? = null
        var loads = 0
        var saves = 0
        var clears = 0

        override suspend fun load(): OAuthTokens? {
            loads++
            return stored
        }

        override suspend fun save(tokens: OAuthTokens) {
            saves++
            stored = tokens
        }

        override suspend fun clear() {
            clears++
            stored = null
        }
    }

    private val delegate = CountingStore()
    private val store = CachedTokenStore(delegate)

    private fun tokens(access: String) = OAuthTokens(access, "refresh-1", Long.MAX_VALUE)

    @Test
    fun `the file is opened once, however many requests ask`() = runTest {
        delegate.stored = tokens("access-1")

        repeat(5) { assertEquals("access-1", store.load()?.accessToken) }

        assertEquals(1, delegate.loads)
    }

    /**
     * "Not read yet" is not "signed out". Without the distinction every request on a signed-out
     * device would re-open the file to be told the same thing.
     */
    @Test
    fun `a device with no session is not asked twice either`() = runTest {
        repeat(3) { assertNull(store.load()) }

        assertEquals(1, delegate.loads)
    }

    /**
     * Write-through, because the pair a refresh bought has to be on disk before the retry it
     * enables leaves the device — and because the file, not this object, is what a relaunch reads.
     */
    @Test
    fun `a saved pair reaches the file and is served from memory afterwards`() = runTest {
        store.save(tokens("access-2"))

        assertEquals("access-2", delegate.stored?.accessToken)
        assertEquals("access-2", store.load()?.accessToken)
        assertEquals("the copy answers the read, not another decryption", 0, delegate.loads)
        assertEquals(1, delegate.saves)
    }

    @Test
    fun `signing out empties both the file and the copy`() = runTest {
        store.save(tokens("access-1"))

        store.clear()

        assertNull(delegate.stored)
        assertNull(store.load())
        assertEquals(1, delegate.clears)
        assertEquals("a cleared store must not fall back to reading the file", 0, delegate.loads)
    }
}
