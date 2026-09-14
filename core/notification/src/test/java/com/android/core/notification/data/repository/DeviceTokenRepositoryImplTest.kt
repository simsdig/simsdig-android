package com.android.core.notification.data.repository

import com.android.core.notification.data.remote.DeviceTokenApiService
import com.android.core.notification.data.remote.dto.RegisterDeviceTokenRequest
import com.android.core.notification.errorResponse
import com.android.core.notification.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * The file that pins the never-throws contract sign-out depends on.
 *
 * `SignOutUseCase` calls `pushTokenLifecycle.onSignedOut()` **first** — while the bearer is still
 * live, because the DELETE is authenticated by the very session about to be destroyed — and its
 * whole body sits inside a `try` that turns any exception into `Resource.Error`. An exception
 * escaping [DeviceTokenRepositoryImpl.unregister] therefore would not merely leave a stale token row
 * on the backend: it would abort `authRepository.signOut()` and the local session would never be
 * cleared, leaving the user signed in to a session they asked to end.
 *
 * That is why both calls are `runCatching { … }.getOrElse { false }` and answer a `Boolean` nobody
 * branches on, and why `FcmPushTokenLifecycle` — which delegates straight through with no
 * `runCatching` of its own — is safe only for as long as these tests stay green.
 */
class DeviceTokenRepositoryImplTest {

    private val api = mockk<DeviceTokenApiService>()
    private val repository = DeviceTokenRepositoryImpl(api)

    /** Both failure branches log, and `android.util.Log` throws on the JVM test classpath. */
    @Before
    fun setUp() {
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    // ---- register ----

    /**
     * `platform` is not decoration: it is what shapes the platform block of the server's outgoing
     * FCM message and what lets Core read a delivery failure back, which a token string alone
     * cannot tell it. It is a Kotlin default, so a caller never names it and nothing but this would
     * notice if the default drifted.
     */
    @Test
    fun `register sends the token under the ANDROID platform`() = runTest {
        val body = slot<RegisterDeviceTokenRequest>()
        coEvery { api.register(capture(body)) } returns Response.success(Unit)

        assertTrue(repository.register("fcm-token-1"))

        assertEquals("fcm-token-1", body.captured.token)
        assertEquals("ANDROID", body.captured.platform)
        assertEquals(RegisterDeviceTokenRequest.ANDROID, body.captured.platform)
        coVerify(exactly = 1) { api.register(any()) }
    }

    @Test
    fun `register reports the status line it got`() = runTest {
        coEvery { api.register(any()) } returns Response.success(Unit)
        assertTrue(repository.register("fcm-token-1"))

        coEvery { api.register(any()) } returns errorResponse(401)
        assertFalse(repository.register("fcm-token-1"))

        coEvery { api.register(any()) } returns errorResponse(500)
        assertFalse(repository.register("fcm-token-1"))
    }

    /**
     * A sign-in behind a captive portal, or one where Firebase answered but Core did not. The login
     * must complete regardless — push is the optional surface and the in-app inbox is the durable
     * one, so a token that failed to register costs notifications, never the session.
     */
    @Test
    fun `register answers false instead of throwing`() = runTest {
        coEvery { api.register(any()) } throws IOException("unreachable")
        assertFalse(repository.register("fcm-token-1"))

        coEvery { api.register(any()) } throws SocketTimeoutException("timeout")
        assertFalse(repository.register("fcm-token-1"))

        coEvery { api.register(any()) } throws IllegalStateException("gson blew up")
        assertFalse(repository.register("fcm-token-1"))
    }

    // ---- unregister ----

    /** No body and no id: the route is keyed on the session, so it can only ever mean "mine". */
    @Test
    fun `unregister names nothing, because the session is the key`() = runTest {
        coEvery { api.unregister() } returns Response.success(204, Unit)

        assertTrue(repository.unregister())

        coVerify(exactly = 1) { api.unregister() }
        coVerify(exactly = 0) { api.register(any()) }
    }

    @Test
    fun `unregister reports the status line it got`() = runTest {
        coEvery { api.unregister() } returns Response.success(Unit)
        assertTrue(repository.unregister())

        coEvery { api.unregister() } returns errorResponse(401)
        assertFalse(repository.unregister())

        coEvery { api.unregister() } returns errorResponse(500)
        assertFalse(repository.unregister())
    }

    /**
     * The one that matters most. An offline logout throws here, and if that escaped it would take
     * `SignOutUseCase` down with it — the local session would survive a sign-out the user asked for.
     */
    @Test
    fun `unregister answers false instead of throwing, so sign-out always completes`() = runTest {
        coEvery { api.unregister() } throws IOException("unreachable")
        assertFalse(repository.unregister())

        coEvery { api.unregister() } throws SocketTimeoutException("timeout")
        assertFalse(repository.unregister())

        coEvery { api.unregister() } throws IllegalStateException("interceptor blew up")
        assertFalse(repository.unregister())
    }
}
