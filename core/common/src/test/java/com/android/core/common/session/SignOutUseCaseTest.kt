package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.oauth.OAuthSessionManager
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.user.UserRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a feature keeps per account and must delete on sign-out (SG-199): every [SignOutCleanup] is
 * run, none of them can fail the sign-out, and none is skipped when the sign-out itself fails.
 */
class SignOutUseCaseTest {

    private val session = mockk<OAuthSessionManager>(relaxed = true)
    private val users = mockk<UserRepository>(relaxed = true)
    private val push = mockk<PushTokenLifecycle>(relaxed = true)

    private class RecordingCleanup(private val fails: Boolean = false) : SignOutCleanup {
        var calls = 0
            private set

        override suspend fun onSignedOut() {
            calls++
            if (fails) throw IllegalStateException("disk full")
        }
    }

    @Test
    fun `every store bound for sign-out is cleared`() = runTest {
        val first = RecordingCleanup()
        val second = RecordingCleanup()

        val result = SignOutUseCase(session, users, push, listOf(first, second))()

        assertTrue(result is Resource.Success)
        assertEquals(1, first.calls)
        assertEquals(1, second.calls)
        coVerify(exactly = 1) { session.signOut() }
    }

    @Test
    fun `a store that cannot be cleared fails neither the sign-out nor the stores after it`() = runTest {
        val broken = RecordingCleanup(fails = true)
        val after = RecordingCleanup()

        val result = SignOutUseCase(session, users, push, listOf(broken, after))()

        assertTrue(result is Resource.Success)
        assertEquals(1, after.calls)
    }

    /** Both callers leave for the sign-in screen even on an error, so the copies have to go anyway. */
    @Test
    fun `the stores are cleared even when the sign-out itself fails`() = runTest {
        coEvery { session.signOut() } throws IllegalStateException("keystore unavailable")
        val cleanup = RecordingCleanup()

        val result = SignOutUseCase(session, users, push, listOf(cleanup))()

        assertTrue(result is Resource.Error)
        assertEquals(1, cleanup.calls)
    }
}
