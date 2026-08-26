package com.android.feature.auth.ui.school

import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.session.GetSessionUseCase
import com.android.core.common.session.SignInWithGoogleUseCase
import com.android.feature.auth.BuildConfig
import com.android.feature.auth.FakeAuthRepository
import com.android.feature.auth.FakePushTokenLifecycle
import com.android.feature.auth.FakeSocialAuthRepository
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
 * The entry point of both flavors since AND-130, and the only screen that decides which server the
 * app talks to: the production `BASE_URL` is a localhost placeholder, so a request goes nowhere real
 * until the picked school's domain has reached [SchoolProvider] and the session store.
 *
 * Which schools are on offer depends on the flavor — staging plus a LAN Core server in development,
 * the live school alone in production — so the expectations below are read from [BuildConfig] and
 * the file is green under `testDevelopmentDebugUnitTest` and `testProductionDebugUnitTest` alike.
 * What is NOT flavor-scoped is the separation: production never lists a non-production server.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SchoolSelectionViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val journal = journal()
    private val session = RecordingSessionRepository(journal)
    private val auth = FakeAuthRepository(journal)
    private val social = FakeSocialAuthRepository(journal)
    private val push = FakePushTokenLifecycle(journal)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        // SchoolProvider is process-wide; a host left behind would route the next test's requests.
        SchoolProvider.setCurrentBaseUrl(null)
    }

    private fun viewModel() = SchoolSelectionViewModel(
        getSessionUseCase = GetSessionUseCase(auth),
        sessionRepository = session,
        signInWithGoogleUseCase = SignInWithGoogleUseCase(social),
        pushTokenLifecycle = push,
    )

    /** The school these tests sign into: the flavor's first entry, staging in development. */
    private fun theSchool(vm: SchoolSelectionViewModel) = vm.uiState.value.schools.first()

    private val expectedSchoolIds =
        if (BuildConfig.IS_DEVELOPMENT) listOf("sman1samarinda-staging", "sman1samarinda-local")
        else listOf("sman1samarinda")

    /**
     * Development takes both hosts from `BuildConfig` — staging is the same value :core:network's
     * development `BASE_URL` carries, and the LAN server is the one the interceptor rewrites to
     * when it is picked. Production names the live host, because there is nothing in `BuildConfig`
     * that holds it.
     */
    private val expectedDomains =
        if (BuildConfig.IS_DEVELOPMENT) listOf(BuildConfig.STAGING_BASE_URL, BuildConfig.LOCAL_BASE_URL)
        else listOf("https://sims.sman1samarinda.sch.id/")

    /** The domain of [theSchool] — what the sign-in tests below expect to be routed to. */
    private val expectedDomain = expectedDomains.first()

    // ---- picking a school ----

    @Test
    fun `this flavor offers its own schools and none is picked yet`() = runTest {
        val vm = viewModel()

        assertEquals(expectedSchoolIds, vm.uiState.value.schools.map { it.id })
        assertEquals(expectedDomains, vm.uiState.value.schools.map { it.domain })
        assertNull(vm.uiState.value.selectedSchool)
    }

    @Test
    fun `the list names only a server this build can actually reach`() = runTest {
        val vm = viewModel()
        val schools = vm.uiState.value.schools

        if (BuildConfig.IS_DEVELOPMENT) {
            // Both are servers DynamicBaseUrlInterceptor rewrites the host to; the production
            // server is deliberately absent, and neither entry may be left without a host.
            assertEquals(
                listOf(BuildConfig.STAGING_BASE_URL, BuildConfig.LOCAL_BASE_URL),
                schools.map { it.domain },
            )
            assertTrue(schools.none { it.domain.isBlank() })
            assertTrue(schools.none { it.domain == "https://sims.sman1samarinda.sch.id/" })
        } else {
            // The sheet filters this same list by name, so an entry that is not here cannot be
            // searched up either. Before AND-130 every user on Play was offered it.
            assertTrue(
                "com.simsdig.app must not offer the staging server to a real user",
                schools.none { it.name.contains("staging", ignoreCase = true) },
            )
            assertTrue(schools.none { it.domain.contains("staging", ignoreCase = true) })
        }
    }

    @Test
    fun `picking a school holds it in state and closes the list, without touching the host yet`() = runTest {
        val vm = viewModel()
        vm.openSchoolList()
        vm.updateSearchQuery("Sam")

        vm.selectSchool(theSchool(vm))

        assertEquals(theSchool(vm), vm.uiState.value.selectedSchool)
        assertFalse(vm.uiState.value.showSchoolListSheet)
        assertEquals("the query belongs to one visit to the list", "", vm.uiState.value.searchQuery)
        assertNull(
            "picking is not committing — the host is only set once the user continues",
            SchoolProvider.getCurrentBaseUrl(),
        )
    }

    @Test
    fun `the typed query is kept verbatim, and the list itself is left unfiltered`() = runTest {
        val vm = viewModel()
        vm.openSchoolList()

        vm.updateSearchQuery("smaN 1")

        assertEquals("smaN 1", vm.uiState.value.searchQuery)
        assertEquals(
            "filtering is the sheet's job — this state carries the query, not the result",
            expectedSchoolIds.size,
            vm.uiState.value.schools.size,
        )
    }

    @Test
    fun `reopening the list starts from an empty query, not the last one typed`() = runTest {
        val vm = viewModel()
        vm.openSchoolList()
        vm.updateSearchQuery("staging")
        vm.closeSchoolList()
        assertEquals("", vm.uiState.value.searchQuery)

        vm.openSchoolList()

        assertTrue(vm.uiState.value.showSchoolListSheet)
        assertEquals("", vm.uiState.value.searchQuery)
    }

    // ---- the school is what sets the server ----

    @Test
    fun `continuing points the client at the selected school's host`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))

        vm.onContinueClicked()

        assertEquals(
            "DynamicBaseUrlInterceptor reads this — without it every request goes to the placeholder",
            expectedDomain,
            SchoolProvider.getCurrentBaseUrl(),
        )
        assertTrue(vm.uiState.value.showLoginSheet)
    }

    @Test
    fun `continuing without a school opens nothing and names no host`() = runTest {
        val vm = viewModel()

        vm.onContinueClicked()

        assertFalse(vm.uiState.value.showLoginSheet)
        assertNull(SchoolProvider.getCurrentBaseUrl())
    }

    @Test
    fun `backing out of the login sheet gives the host back`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
        vm.onContinueClicked()

        vm.dismissLogin()

        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertFalse(vm.uiState.value.showLoginSheet)
    }

    // ---- the WebView token path ----

    @Test
    fun `a signed-in session is written, base url and all, before Home is announced`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
        vm.onContinueClicked()
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(
            "the picked school's domain has to outlive this screen, or the next launch is lost",
            expectedDomain,
            session.storedBaseUrl,
        )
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
        assertEquals(listOf(SchoolSelectionEffect.NavigateToHome), effects)
        assertHappensBefore(journal, "saveSession", "effect:NavigateToHome")
        assertTrue(vm.uiState.value.isLoggedIn)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.showLoginSheet)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `the token is persisted before the session is fetched, so the request carries it`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
        auth.enqueue(Resource.Success(sessionResp()))

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertHappensBefore(journal, "saveToken", "getSession")
        assertHappensBefore(journal, "saveBaseUrl", "getSession")
    }

    @Test
    fun `a token that arrives with no school selected is refused before anything is written`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals("Sekolah tidak dipilih", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("nothing may be stored against a server we cannot name", emptyList<String>(), journal)
        assertEquals(0, auth.calls)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `a session the server will not return clears what was written and gives the host back`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
        vm.onContinueClicked()
        repeat(3) { auth.enqueue(Resource.Error("Sesi tidak ditemukan (E-100003)")) }
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertTrue(journal.contains("clearSession"))
        assertNull(session.storedToken)
        assertNull(
            "a half-written session must not leave the app pointed at that school",
            SchoolProvider.getCurrentBaseUrl(),
        )
        assertEquals(
            "Gagal memuat sesi: Sesi tidak ditemukan (E-100003)",
            vm.uiState.value.errorMessage,
        )
        assertFalse(vm.uiState.value.isLoggedIn)
        assertFalse(vm.uiState.value.showLoginSheet)
        assertTrue("nowhere to navigate to", effects.isEmpty())
    }

    @Test
    fun `a session fetch that fails twice is retried, and the third answer signs the user in`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
        auth.enqueue(
            Resource.Error("Tidak ada koneksi internet"),
            Resource.Error("Tidak ada koneksi internet"),
            Resource.Success(sessionResp()),
        )
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(3, auth.calls)
        assertEquals(listOf(SchoolSelectionEffect.NavigateToHome), effects)
        assertTrue(vm.uiState.value.isLoggedIn)
    }

    @Test
    fun `a session store that will not take the write says so instead of hanging on the spinner`() = runTest {
        session.saveSessionFailure = IOException("DataStore is out of space")
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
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
        vm.selectSchool(theSchool(vm))

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals("web-token", session.storedToken)
        assertEquals(
            "the school's domain is written on the way in and survives too",
            expectedDomain,
            session.storedBaseUrl,
        )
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
        vm.selectSchool(theSchool(vm))
        social.answer = { Resource.Success("bearer-google") }
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onGoogleIdTokenReceived("google-id-token")
        advanceUntilIdle()

        assertEquals(listOf("google-id-token"), social.idTokens)
        assertEquals("bearer-google", session.savedSessions.single().token)
        assertEquals(
            "the exchange is cookieless, so the host has to be set before it goes out",
            expectedDomain,
            SchoolProvider.getCurrentBaseUrl(),
        )
        assertHappensBefore(journal, "exchangeGoogleIdToken", "saveToken")
        assertHappensBefore(journal, "saveSession", "effect:NavigateToHome")
        assertEquals(listOf(SchoolSelectionEffect.NavigateToHome), effects)
    }

    @Test
    fun `google sign-in without a school never reaches the exchange`() = runTest {
        val vm = viewModel()

        vm.onGoogleIdTokenReceived("google-id-token")
        advanceUntilIdle()

        assertEquals("Sekolah tidak dipilih", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(
            "there is no host to send the exchange to yet",
            social.idTokens.isEmpty(),
        )
        assertNull(SchoolProvider.getCurrentBaseUrl())
    }

    @Test
    fun `an exchange the backend refuses gives the host back and surfaces its message`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
        social.answer = { Resource.Error("Akun Google Anda belum tertaut (E-100011)") }

        vm.onGoogleIdTokenReceived("google-id-token")
        advanceUntilIdle()

        assertEquals("Akun Google Anda belum tertaut (E-100011)", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertEquals(0, auth.calls)
        assertFalse(journal.contains("saveToken"))
    }

    @Test
    fun `an exchange that succeeds with an empty bearer is a failure, not a sign-in`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
        social.answer = { Resource.Success("") }

        vm.onGoogleIdTokenReceived("google-id-token")
        advanceUntilIdle()

        assertEquals("Token tidak valid", vm.uiState.value.errorMessage)
        assertNull(SchoolProvider.getCurrentBaseUrl())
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
        vm.selectSchool(theSchool(vm))
        auth.enqueue(Resource.Success(sessionResp()))

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(1, push.signedInCalls)
        assertHappensBefore(journal, "saveSession", "registerPushToken")
    }

    @Test
    fun `a sign-in that never got a session registers nothing for push`() = runTest {
        val vm = viewModel()
        vm.selectSchool(theSchool(vm))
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
        vm.selectSchool(theSchool(vm))
        auth.enqueue(Resource.Success(sessionResp()))
        val effects = record(vm.effect, journal)

        vm.onTokenReceived("web-token")
        advanceUntilIdle()

        assertEquals(1, push.signedInCalls)
        assertEquals("nothing to send, and nothing sent", 0, push.registrationsSent)
        assertEquals(listOf(SchoolSelectionEffect.NavigateToHome), effects)
        assertTrue(vm.uiState.value.isLoggedIn)
    }
}
