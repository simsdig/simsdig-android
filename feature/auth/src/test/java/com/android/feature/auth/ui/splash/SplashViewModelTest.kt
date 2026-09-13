package com.android.feature.auth.ui.splash

import com.android.core.common.AuthTokenProvider
import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.session.SyncSessionUseCase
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
 * name a server — and routes to Home or to the school picker.
 *
 * Flavor-blind since AND-130: a development build used to skip the picker and seed the staging host
 * from `BuildConfig` instead, so this file asserted two different destinations depending on the
 * variant under test. There is one answer now, and it is the same under
 * `testDevelopmentDebugUnitTest` and `testProductionDebugUnitTest`.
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
        syncSessionUseCase = SyncSessionUseCase(user, session),
        pushTokenLifecycle = push,
    )

    /**
     * A launch with no usable session always asks which school, in either flavor — and names no host
     * on the way out. Naming one here is what let a development build bypass the picker (AND-130);
     * the host is the picker's to set, from what the user chose.
     */
    private fun assertAsksWhichSchool(vm: SplashViewModel) {
        assertEquals(SplashState.NavigateToSchoolSelection, vm.splashState.value)
        assertNull(
            "the picker sets the host from the school that was picked, and nothing else may",
            SchoolProvider.getCurrentBaseUrl(),
        )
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
        // The access token is deliberately NOT restored here since SG-4: AuthInterceptor asks the
        // token store on the first request, and refreshes it there if the night was long enough.
        assertFalse("a good session must survive the launch", journal.contains("clearSession"))
    }

    @Test
    fun `the current user is refreshed on every relaunch, before the device re-registers`() = runTest {
        session.storedToken = "saved-token"
        session.storedBaseUrl = restoredBaseUrl

        viewModel()
        advanceUntilIdle()

        assertEquals(1, user.reads)
        assertHappensBefore(journal, "readCurrentUser", "registerPushToken")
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

    /**
     * The clear is not housekeeping: an app updated from a pre-SG-4 build still has the old
     * plaintext `session_token` in preferences, and this launch — the first one that finds no OAuth
     * pair — is where that credential stops existing on the device.
     */
    @Test
    fun `nothing stored asks who is signing in, and drops what an older build left behind`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertAsksWhichSchool(vm)
        assertTrue(journal.contains("clearSession"))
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
        assertAsksWhichSchool(vm)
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

        assertAsksWhichSchool(vm)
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
