package com.android.core.notification.push

import android.util.Log
import com.android.core.common.session.SessionRepository
import com.android.core.notification.domain.repository.DeviceTokenRepository
import com.android.core.notification.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The one place the device token is handed to, or taken back from, Core.
 *
 * `onSignedIn` runs on every launch — `LoginViewModel`, `SchoolSelectionViewModel` and
 * `SplashViewModel` all call it, each inside `withContext(NonCancellable)` — and there is no local
 * "already registered" short-circuit: idempotency is entirely the server's delete-then-create. The
 * only local guard is the session token, and it answers before Firebase or the network is touched,
 * which is what keeps a signed-out process from registering a token to nobody.
 *
 * On the JVM test classpath `FirebaseMessaging.getInstance()` has no initialised `FirebaseApp` and
 * throws, so `currentFcmToken()` answers null and registration is skipped. That is not only an
 * artefact of the test: it is what a handset without Play Services, or one whose registration call
 * the network refused, looks like — and from the caller's side a skipped registration is
 * indistinguishable from a completed one. (Until SG-4 it was also every `development` build, which
 * had no Firebase client; both flavors are registered now.)
 */
class FcmPushTokenLifecycleTest {

    private val sessionRepository = mockk<SessionRepository>()
    private val deviceTokenRepository = mockk<DeviceTokenRepository>()
    private val lifecycle = FcmPushTokenLifecycle(sessionRepository, deviceTokenRepository)

    @Before
    fun setUp() {
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    // ---- signing in ----

    /**
     * Read from disk rather than from `AuthTokenProvider`, because this also runs from the messaging
     * service, whose process can start without any screen having restored the in-memory copy.
     */
    @Test
    fun `no session means the network is never touched`() = runTest {
        coEvery { sessionRepository.getToken() } returns null

        lifecycle.onSignedIn()

        coVerify(exactly = 1) { sessionRepository.getToken() }
        coVerify(exactly = 0) { deviceTokenRepository.register(any()) }
        coVerify(exactly = 0) { deviceTokenRepository.unregister() }
        verify { Log.d("PushTokenLifecycle", "No session, skipping device token registration") }
    }

    /** A stored-but-empty token is no session either — the guard is `isNullOrBlank`, not `== null`. */
    @Test
    fun `a blank session token is treated as no session`() = runTest {
        coEvery { sessionRepository.getToken() } returns "   "

        lifecycle.onSignedIn()

        coVerify(exactly = 0) { deviceTokenRepository.register(any()) }
    }

    /**
     * A live session gets past the guard and asks Firebase, which on this classpath — as on a
     * handset without Play Services — has nothing to give. `currentFcmToken()` returns null,
     * registration is skipped, and nothing throws: null is a normal answer here, not an error.
     */
    @Test
    fun `a live session with no Firebase registers nothing and does not throw`() = runTest {
        coEvery { sessionRepository.getToken() } returns "bearer-token"

        lifecycle.onSignedIn()

        coVerify(exactly = 1) { sessionRepository.getToken() }
        coVerify(exactly = 0) { deviceTokenRepository.register(any()) }
    }

    // ---- signing out ----

    /**
     * No session check on the way out. The DELETE is authenticated by the session being destroyed,
     * so it is sent while the bearer is still live and there is nothing local left to consult.
     */
    @Test
    fun `signing out unregisters without asking about the session first`() = runTest {
        coEvery { deviceTokenRepository.unregister() } returns true

        lifecycle.onSignedOut()

        coVerify(exactly = 1) { deviceTokenRepository.unregister() }
        coVerify(exactly = 0) { sessionRepository.getToken() }
        verify { Log.d("PushTokenLifecycle", "Device token unregistered: true") }
    }

    /**
     * A failed unregister is logged and dropped — nothing branches on it. The row is left stale on
     * the backend, which the next sign-in on this handset overwrites anyway, and the sign-out that
     * called this still completes.
     */
    @Test
    fun `a failed unregister passes through unchanged rather than becoming an exception`() = runTest {
        coEvery { deviceTokenRepository.unregister() } returns false

        lifecycle.onSignedOut()

        verify { Log.d("PushTokenLifecycle", "Device token unregistered: false") }
    }

    /**
     * There is no `runCatching` here: the never-throws guarantee lives entirely in
     * `DeviceTokenRepositoryImpl`. This pins where the safety actually is, so a future repository
     * that starts throwing is understood to be breaking sign-out rather than merely this call.
     */
    @Test
    fun `nothing here guards a throwing repository — the guarantee is the repository's`() = runTest {
        coEvery { deviceTokenRepository.unregister() } throws IllegalStateException("boom")

        val thrown = runCatching { lifecycle.onSignedOut() }.exceptionOrNull()

        assertTrue(
            "if this ever changes, DeviceTokenRepositoryImpl is the file that must keep the promise",
            thrown is IllegalStateException,
        )
    }
}
