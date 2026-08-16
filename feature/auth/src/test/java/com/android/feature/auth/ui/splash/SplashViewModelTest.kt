package com.android.feature.auth.ui.splash

import com.android.core.common.AuthTokenProvider
import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.auth.BuildConfig
import com.android.feature.auth.FakePushTokenLifecycle
import com.android.feature.auth.FakeUserRepository
import com.android.feature.auth.RecordingSessionRepository
import com.android.feature.auth.assertHappensBefore
import com.android.feature.auth.journal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * The gate every launch passes through. It answers one question — is there a session, and does it
 * name a server — and the three answers route three different ways.
 *
 * Written against [BuildConfig] rather than a hardcoded destination, so the file is green under
 * both `testDevelopmentDebugUnitTest` and `testProductionDebugUnitTest`. Only the former is the
 * variant Kover measures.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SplashViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val journal = journal()
    private val session = RecordingSessionRepository(journal)
    private val user = FakeUserRepository(journal)
    private val push = FakePushTokenLifecycle(journal)

    private val restoredBaseUrl = "https://sims.sman1samarinda.sch.id/"

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        // Both providers are process-wide; anything left behind would leak into the next test.
        SchoolProvider.setCurrentBaseUrl(null)
        AuthTokenProvider.setToken(null)
    }

    private fun viewModel() = SplashViewModel(
        sessionRepository = session,
        getCurrentUserUseCase = GetCurrentUserUseCase(user),
        pushTokenLifecycle = push,
    )

    /**
     * Where a launch with no usable session goes: development already knows its server, so it drops
     * straight onto the login sheet; production has to ask which school first.
     */
    private fun signedOutDestination(): SplashState =
        if (BuildConfig.IS_DEVELOPMENT) SplashState.NavigateToLogin
        else SplashState.NavigateToSchoolSelection

    /** Development seeds staging on the way out; production leaves the host for the picker to set. */
    private fun assertSignedOutHost() {
        if (BuildConfig.IS_DEVELOPMENT) {
            assertEquals(BuildConfig.STAGING_BASE_URL, SchoolProvider.getCurrentBaseUrl())
        } else {
            assertNull(SchoolProvider.getCurrentBaseUrl())
        }
    }

    @Test
    fun `the splash holds on Loading until the session question is answered`() = runTest {
        val vm = viewModel()

        assertEquals(SplashState.Loading, vm.splashState.value)

        advanceUntilIdle()

        assertFalse(vm.splashState.value == SplashState.Loading)
    }

    // ---- a session that is still good ----

    @Test
    fun `a stored token and base url are restored, and the launch goes straight Home`() = runTest {
        session.storedToken = "saved-token"
        session.storedBaseUrl = restoredBaseUrl

        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(SplashState.NavigateToHome, vm.splashState.value)
        assertEquals(
            "every request this launch makes is routed by this",
            restoredBaseUrl,
            SchoolProvider.getCurrentBaseUrl(),
        )
        assertEquals(
            "AuthInterceptor reads the in-memory copy, not DataStore",
            "saved-token",
            AuthTokenProvider.getToken(),
        )
        assertFalse("a good session must survive the launch", journal.contains("clearSession"))
    }

    @Test
    fun `the current user is refreshed on every relaunch, before the device re-registers`() = runTest {
        session.storedToken = "saved-token"
        session.storedBaseUrl = restoredBaseUrl

        viewModel()
        advanceUntilIdle()

        assertEquals(1, user.reads)
        assertHappensBefore(journal, "prefetchCurrentUser", "registerPushToken")
    }

    @Test
    fun `a prefetch that blows up still lands on Home`() = runTest {
        user.answer = { throw IOException("the network dropped mid-prefetch") }
        session.storedToken = "saved-token"
        session.storedBaseUrl = restoredBaseUrl

        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(
            "an offline launch with a stored session is still a signed-in launch",
            SplashState.NavigateToHome,
            vm.splashState.value,
        )
        assertFalse(journal.contains("clearSession"))
    }

    @Test
    fun `a prefetch the server refuses is carried on past, not surfaced`() = runTest {
        user.answer = { Resource.Error("Pengguna tidak ditemukan (E-100002)") }
        session.storedToken = "saved-token"
        session.storedBaseUrl = restoredBaseUrl

        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(SplashState.NavigateToHome, vm.splashState.value)
    }

    // ---- no session at all ----

    @Test
    fun `nothing stored asks who is signing in, and leaves the store untouched`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(signedOutDestination(), vm.splashState.value)
        assertSignedOutHost()
        assertFalse(
            "there is nothing to clear, and clearing writes to DataStore for no reason",
            journal.contains("clearSession"),
        )
        assertNull(AuthTokenProvider.getToken())
        assertEquals(0, user.reads)
        assertEquals(0, push.signedInCalls)
    }

    // ---- a session the launch has to reject ----

    @Test
    fun `a token with no base url is thrown away rather than aimed at the placeholder host`() = runTest {
        // The production BASE_URL is a localhost placeholder, so a token with no school behind it
        // cannot be used — it has to be cleared, not carried into Home.
        session.storedToken = "orphan-token"
        session.storedBaseUrl = null

        val vm = viewModel()
        advanceUntilIdle()

        assertTrue("this is the one path that has to clear state", journal.contains("clearSession"))
        assertNull(session.storedToken)
        assertEquals(signedOutDestination(), vm.splashState.value)
        assertSignedOutHost()
        assertNull(
            "nothing may be authenticated with a bearer we just threw away",
            AuthTokenProvider.getToken(),
        )
        assertEquals(0, user.reads)
        assertEquals(0, push.signedInCalls)
    }

    @Test
    fun `a session store that cannot be read falls back to signing in rather than crashing`() = runTest {
        session.readFailure = IllegalStateException("DataStore file is unreadable")

        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(signedOutDestination(), vm.splashState.value)
        assertSignedOutHost()
        assertEquals(0, push.signedInCalls)
    }

    // ---- push registration ----

    @Test
    fun `a restored session re-registers this device once`() = runTest {
        session.storedToken = "saved-token"
        session.storedBaseUrl = restoredBaseUrl

        viewModel()
        advanceUntilIdle()

        assertEquals(
            "the FCM token can be reissued while the app is closed, so every launch re-registers",
            1,
            push.signedInCalls,
        )
        assertEquals(1, push.registrationsSent)
    }

    @Test
    fun `no fcm token to register still lets the launch reach Home`() = runTest {
        // The development flavor: Firebase is off there because only com.simsdig.app is registered,
        // so currentFcmToken() is null and the lifecycle returns without a request.
        push.hasFcmToken = false
        session.storedToken = "saved-token"
        session.storedBaseUrl = restoredBaseUrl

        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(1, push.signedInCalls)
        assertEquals("nothing to send, and nothing sent", 0, push.registrationsSent)
        assertEquals(SplashState.NavigateToHome, vm.splashState.value)
    }
}
