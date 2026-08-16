package com.android.feature.auth.ui.login

import com.android.core.common.Resource
import com.android.core.common.session.GetSessionUseCase
import com.android.core.common.session.SignInWithGoogleUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.auth.BuildConfig
import com.android.feature.auth.FakeAuthRepository
import com.android.feature.auth.FakePushTokenLifecycle
import com.android.feature.auth.FakeSocialAuthRepository
import com.android.feature.auth.FakeUserRepository
import com.android.feature.auth.RecordingSessionRepository
import com.android.feature.auth.assertHappensBefore
import com.android.feature.auth.journal
import com.android.feature.auth.record
import com.android.feature.auth.sessionResp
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
import kotlinx.coroutines.CancellationException

/**
 * The WebView login sheet, and the flow both sign-in surfaces share: token → get-session →
 * save-session → prefetch → Home. Unlike the school screen this one never picks a server; the
 * development flavor already knows its own.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val journal = journal()
    private val session = RecordingSessionRepository(journal)
    private val auth = FakeAuthRepository(journal)
    private val social = FakeSocialAuthRepository(journal)
    private val user = FakeUserRepository(journal)
    private val push = FakePushTokenLifecycle(journal)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LoginViewModel(
        getSessionUseCase = GetSessionUseCase(auth),
        sessionRepository = session,
        getCurrentUserUseCase = GetCurrentUserUseCase(user),
        signInWithGoogleUseCase = SignInWithGoogleUseCase(social),
        pushTokenLifecycle = push,
    )

    // ---- the WebView token path ----

    @Test
    fun `the session is written before Home is announced`() = runTest {
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(
            RecordingSessionRepository.SavedSession(
                token = "web-token",
                userId = "user-1",
                userName = "Budi Santoso",
                userEmail = "budi@sman1samarinda.sch.id",
                userProfile = "uploads/budi.jpg",
            ),
            session.savedSessions.single(),
        )
        assertEquals(listOf(listOf("access:course", "read:schedule")), session.savedPermissions)
        assertEquals(listOf(listOf("STUDENT")), session.savedRoles)
        assertHappensBefore(journal, "saveSession", "effect:NavigateToHome")
        assertEquals(listOf(LoginEffect.NavigateToHome), effects)
        assertTrue(vm.uiState.value.isLoggedIn)
        assertEquals("web-token", vm.uiState.value.sessionToken)
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `the token is persisted before the session is fetched, so AuthInterceptor can attach it`() = runTest {
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertHappensBefore(journal, "saveToken", "getSession")
        assertEquals("web-token", session.storedToken)
    }

    @Test
    fun `the development flavor names its own server before signing in`() = runTest {
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        // Production reaches this screen only from the school picker, which has already saved the
        // base url; development has no picker and hardcodes staging instead.
        if (BuildConfig.IS_DEVELOPMENT) {
            assertEquals(BuildConfig.STAGING_BASE_URL, session.storedBaseUrl)
            assertHappensBefore(journal, "saveBaseUrl", "getSession")
        } else {
            assertNull(session.storedBaseUrl)
            assertFalse(journal.contains("saveBaseUrl"))
        }
    }

    @Test
    fun `the current user is prefetched before Home, so the next screen is not handed UNKNOWN`() = runTest {
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))
        record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(1, user.reads)
        assertHappensBefore(journal, "saveSession", "prefetchCurrentUser")
        assertHappensBefore(journal, "prefetchCurrentUser", "effect:NavigateToHome")
    }

    @Test
    fun `a prefetch that blows up does not cost the user their sign-in`() = runTest {
        user.answer = { throw IOException("the network dropped mid-prefetch") }
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(
            "the session is already saved — a stale user type is not worth failing the login over",
            listOf(LoginEffect.NavigateToHome),
            effects,
        )
        assertTrue(vm.uiState.value.isLoggedIn)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `a prefetch the server refuses is carried on past, not surfaced`() = runTest {
        user.answer = { Resource.Error("Pengguna tidak ditemukan (E-100002)") }
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(listOf(LoginEffect.NavigateToHome), effects)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `a session the server rejects clears the token and reports the failure`() = runTest {
        val vm = viewModel()
        repeat(3) { auth.enqueue(Resource.Error("Sesi tidak ditemukan (E-100003)")) }
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertTrue(journal.contains("clearSession"))
        assertNull(session.storedToken)
        assertEquals(
            "Gagal memuat sesi: Sesi tidak ditemukan (E-100003)",
            vm.uiState.value.errorMessage,
        )
        assertFalse(vm.uiState.value.isLoggedIn)
        assertFalse(vm.uiState.value.isLoading)
        assertTrue("nowhere to navigate to", effects.isEmpty())
        assertEquals("a rejected bearer never reaches the user prefetch", 0, user.reads)
    }

    @Test
    fun `a session fetch that fails twice is retried, and the third answer signs the user in`() = runTest {
        val vm = viewModel()
        auth.enqueue(
            Resource.Error("Tidak ada koneksi internet"),
            Resource.Error("Tidak ada koneksi internet"),
            Resource.Success(sessionResp()),
        )
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(3, auth.calls)
        assertEquals(listOf(LoginEffect.NavigateToHome), effects)
        assertFalse(journal.contains("clearSession"))
    }

    @Test
    fun `a session store that will not take the write says so instead of hanging on the spinner`() = runTest {
        session.saveSessionFailure = IOException("DataStore is out of space")
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(
            "Gagal menyimpan sesi: DataStore is out of space",
            vm.uiState.value.errorMessage,
        )
        assertFalse("a stuck spinner is the one outcome with no way out", vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isLoggedIn)
        assertTrue(effects.isEmpty())
        assertEquals(0, push.signedInCalls)
    }

    @Test
    fun `leaving the screen mid-fetch still leaves the token behind`() = runTest {
        // Cancelling the scope is what clearing this ViewModel does; the token has already been
        // minted by then, and losing it would make the user sign in a second time for nothing.
        auth.failure = CancellationException("the screen was left before the session arrived")
        val vm = viewModel()

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals("web-token", session.storedToken)
        assertEquals(
            "written once on the way in, and again on the way out",
            2,
            journal.count { it == "saveToken" },
        )
        assertFalse("an interrupted sign-in is not a failed one", journal.contains("clearSession"))
    }

    // ---- the native Google path ----

    @Test
    fun `the bearer the exchange returns is what the session is saved with`() = runTest {
        val vm = viewModel()
        social.answer = { Resource.Success("bearer-google") }
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onGoogleIdTokenReceived("google-id-token")
        advanceUntilIdle()

        assertEquals(listOf("google-id-token"), social.idTokens)
        assertEquals("bearer-google", session.savedSessions.single().token)
        assertEquals("bearer-google", vm.uiState.value.sessionToken)
        assertHappensBefore(journal, "exchangeGoogleIdToken", "saveToken")
        assertHappensBefore(journal, "saveSession", "effect:NavigateToHome")
        assertEquals(listOf(LoginEffect.NavigateToHome), effects)
    }

    @Test
    fun `a bearer the exchange just minted but get-session refuses is a session failure`() = runTest {
        // The nastiest of the Google failures: everything looked like it worked, right up to the
        // last call. It has to read as a session problem, not as a sign-in the user can retry.
        val vm = viewModel()
        social.answer = { Resource.Success("bearer-google") }
        repeat(3) { auth.enqueue(Resource.Error("Sesi tidak ditemukan (E-100003)")) }
        val effects = record(vm.effect, journal)

        vm.onGoogleIdTokenReceived("google-id-token")
        advanceUntilIdle()

        assertEquals(
            "Gagal memuat sesi: Sesi tidak ditemukan (E-100003)",
            vm.uiState.value.errorMessage,
        )
        assertTrue(journal.contains("clearSession"))
        assertNull(session.storedToken)
        assertFalse(vm.uiState.value.isLoggedIn)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `an exchange the backend refuses surfaces its message and writes nothing`() = runTest {
        val vm = viewModel()
        social.answer = { Resource.Error("Akun Google Anda belum terdaftar (E-100011)") }

        vm.onGoogleIdTokenReceived("google-id-token")
        advanceUntilIdle()

        assertEquals("Akun Google Anda belum terdaftar (E-100011)", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(journal.contains("saveToken"))
        assertEquals(0, auth.calls)
    }

    @Test
    fun `an exchange that succeeds with an empty bearer is a failure, not a sign-in`() = runTest {
        val vm = viewModel()
        social.answer = { Resource.Success("") }

        vm.onGoogleIdTokenReceived("google-id-token")
        advanceUntilIdle()

        assertEquals("Token tidak valid", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(journal.contains("saveToken"))
    }

    // ---- errors raised by the UI layer ----

    @Test
    fun `a credential manager error is surfaced and stops the spinner, then clears`() = runTest {
        val vm = viewModel()

        vm.showError("Tidak ada akun Google di perangkat ini")

        assertEquals("Tidak ada akun Google di perangkat ini", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)

        vm.clearError()

        assertNull(vm.uiState.value.errorMessage)
    }

    // ---- push registration ----

    @Test
    fun `the device is registered for push once, and only after the session is written`() = runTest {
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(1, push.signedInCalls)
        assertEquals(1, push.registrationsSent)
        assertHappensBefore(journal, "saveSession", "registerPushToken")
    }

    @Test
    fun `a sign-in that never got a session registers nothing for push`() = runTest {
        val vm = viewModel()
        repeat(3) { auth.enqueue(Resource.Error("Sesi tidak ditemukan (E-100003)")) }

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(
            "a token this device is not authenticated with must not be registered",
            0,
            push.signedInCalls,
        )
    }

    @Test
    fun `no fcm token to register still leaves the user signed in and on their way Home`() = runTest {
        // The development flavor: Firebase is off there because only com.simsdig.app is registered,
        // so currentFcmToken() is null and the lifecycle returns without a request.
        push.hasFcmToken = false
        val vm = viewModel()
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(1, push.signedInCalls)
        assertEquals("nothing to send, and nothing sent", 0, push.registrationsSent)
        assertEquals(listOf(LoginEffect.NavigateToHome), effects)
        assertTrue(vm.uiState.value.isLoggedIn)
    }
}
