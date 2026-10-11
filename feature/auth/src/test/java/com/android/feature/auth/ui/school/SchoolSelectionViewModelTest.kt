package com.android.feature.auth.ui.school

import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.AuthTokenProvider
import com.android.core.common.oauth.CompleteSignInUseCase
import com.android.core.common.oauth.OAuthAuthorization
import com.android.core.common.oauth.OAuthSessionManager
import com.android.core.common.oauth.RefreshOutcome
import com.android.core.common.oauth.StartSignInUseCase
import com.android.core.common.oauth.TokenRefreshCoordinator
import com.android.core.common.schools.GetSchoolsUseCase
import com.android.core.common.session.SyncSessionUseCase
import com.android.feature.auth.BuildConfig
import com.android.feature.auth.FakeOAuthCallbacks
import com.android.feature.auth.FakeOAuthRepository
import com.android.feature.auth.FakePendingAuthorizations
import com.android.feature.auth.FakePushTokenLifecycle
import com.android.feature.auth.FakeSchoolDirectoryRepository
import com.android.feature.auth.FakeTokenStore
import com.android.feature.auth.FakeUserRepository
import com.android.feature.auth.RecordingSessionRepository
import com.android.feature.auth.directorySchool
import com.android.feature.auth.assertHappensBefore
import com.android.feature.auth.journal
import com.android.feature.auth.record
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestScope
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
 * Where that list comes from depends on the flavor since SG-4 — the central host in production, the
 * two build-time servers in development — so the expectations below are read from [BuildConfig] and
 * the file is green under `testDevelopmentDebugUnitTest` and `testProductionDebugUnitTest` alike.
 * What is NOT flavor-scoped is the separation: production never lists a non-production server, and
 * development never asks the directory for one (AND-130).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SchoolSelectionViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val journal = journal()
    private val session = RecordingSessionRepository(journal)
    private val tokens = FakeTokenStore(journal)
    private val oauth = FakeOAuthRepository(journal)
    private val pending = FakePendingAuthorizations(journal)
    private val callbacks = FakeOAuthCallbacks()
    private val users = FakeUserRepository(journal)
    private val push = FakePushTokenLifecycle(journal)
    private val schools = FakeSchoolDirectoryRepository(journal)

    /**
     * The real manager over fakes, rather than a mock: the sign-in half of these tests is about
     * what actually ends up stored, and the manager is what stores it. Its refresh path is stubbed
     * out — nothing on this screen has a token old enough to renew.
     */
    private val sessionManager = OAuthSessionManager(
        tokenStore = tokens,
        refreshCoordinator = TokenRefreshCoordinator(tokens) { RefreshOutcome.Failed() },
        repository = oauth,
        currentBaseUrl = { session.storedBaseUrl },
        saveBaseUrl = { session.saveBaseUrl(it) },
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        // Both are process-wide; a value left behind would route the next test's requests or key
        // its caches to a session that is over.
        SchoolProvider.setCurrentBaseUrl(null)
        AuthTokenProvider.setToken(null)
    }

    private fun newViewModel() = SchoolSelectionViewModel(
        getSchoolsUseCase = GetSchoolsUseCase(schools),
        startSignInUseCase = StartSignInUseCase(oauth, pending),
        completeSignInUseCase = CompleteSignInUseCase(sessionManager, pending),
        syncSessionUseCase = SyncSessionUseCase(users, session),
        sessionRepository = session,
        callbacks = callbacks,
        pushTokenLifecycle = push,
    )

    /** The callback link the browser would come back with, carrying whatever `state` was minted. */
    private fun callbackUrl(
        code: String = "one-time-code",
        state: String? = null,
    ): String {
        val actualState = state ?: pending.stored?.state.orEmpty()
        return "${OAuthAuthorization.REDIRECT_URI}?code=$code&state=$actualState"
    }

    /**
     * A ViewModel whose list has already arrived, which every test below the picker section starts
     * from: loading it is a coroutine now, so nothing is on screen until the dispatcher has run.
     *
     * The journal is emptied afterwards on purpose. Startup reads the remembered school, and the
     * sign-in tests assert the *order* of what a sign-in writes — a log that already carried the
     * picker's own reads would say nothing about that. What startup does is asserted in the picker
     * tests, which build the ViewModel themselves.
     */
    private fun TestScope.startedViewModel(): SchoolSelectionViewModel {
        val vm = newViewModel()
        advanceUntilIdle()
        journal.clear()
        return vm
    }

    /** The school these tests sign into: the flavor's first entry, staging in development. */
    private fun theSchool(vm: SchoolSelectionViewModel) = vm.uiState.value.schools.first()

    private val expectedSchoolIds =
        if (!BuildConfig.IS_DEVELOPMENT) listOf(directorySchool().npsn)
        else listOf("sman1samarinda-staging", "sman1samarinda-local")

    /**
     * Development takes both hosts from `BuildConfig` — staging is the same value :core:network's
     * development `BASE_URL` carries, and the LAN server is the one the interceptor rewrites to
     * when it is picked. Production takes them from the central host, so the expectation is
     * whatever that list answered.
     */
    private val expectedDomains =
        if (!BuildConfig.IS_DEVELOPMENT) listOf(directorySchool().baseUrl)
        else listOf(BuildConfig.STAGING_BASE_URL, BuildConfig.LOCAL_BASE_URL)

    /** The base URL of [theSchool] — what the sign-in tests below expect to be routed to. */
    private val expectedDomain = expectedDomains.first()

    // ---- picking a school ----

    @Test
    fun `this flavor offers its own schools and none is picked yet`() = runTest {
        val vm = startedViewModel()

        assertEquals(expectedSchoolIds, vm.uiState.value.schools.map { it.npsn })
        assertEquals(expectedDomains, vm.uiState.value.schools.map { it.baseUrl })
        assertNull(vm.uiState.value.selectedSchool)
        assertFalse(vm.uiState.value.isLoadingSchools)
        assertNull(vm.uiState.value.schoolsError)
    }

    @Test
    fun `only production asks the central host for the list`() = runTest {
        startedViewModel()

        if (!BuildConfig.IS_DEVELOPMENT) {
            assertEquals("the list is fetched once, at start", 1, schools.calls)
        } else {
            assertEquals(
                "the directory lists servers this build must not sign into (AND-130)",
                0,
                schools.calls,
            )
        }
    }

    @Test
    fun `a school added to the directory needs no app release`() = runTest {
        if (BuildConfig.IS_DEVELOPMENT) return@runTest

        val added = directorySchool(
            npsn = "30401067",
            name = "SMAN 2 Samarinda",
            baseUrl = "https://sims.sman2samarinda.sch.id/",
        )
        schools.answer = { Resource.Success(listOf(directorySchool(), added)) }

        val vm = startedViewModel()

        assertEquals(
            listOf(directorySchool().npsn, added.npsn),
            vm.uiState.value.schools.map { it.npsn },
        )
        assertEquals(
            "the logo travels with the entry instead of being bundled",
            listOf(directorySchool().logoUrl, added.logoUrl),
            vm.uiState.value.schools.map { it.logoUrl },
        )
    }

    @Test
    fun `a list that could not be loaded is held with a way back, and the retry fills it`() = runTest {
        if (BuildConfig.IS_DEVELOPMENT) return@runTest

        schools.answer = { Resource.Error("Tidak ada koneksi internet") }
        val vm = startedViewModel()

        assertEquals("Tidak ada koneksi internet", vm.uiState.value.schoolsError)
        assertTrue(vm.uiState.value.schools.isEmpty())
        assertFalse("a spinner that never stops is the one state with no way out", vm.uiState.value.isLoadingSchools)

        schools.answer = { Resource.Success(listOf(directorySchool())) }
        vm.retryLoadSchools()
        advanceUntilIdle()

        assertEquals(listOf(directorySchool().baseUrl), vm.uiState.value.schools.map { it.baseUrl })
        assertNull(vm.uiState.value.schoolsError)
    }

    @Test
    fun `an empty directory says so instead of showing an empty sheet`() = runTest {
        if (BuildConfig.IS_DEVELOPMENT) return@runTest

        schools.answer = { Resource.Success(emptyList()) }

        val vm = startedViewModel()

        assertTrue(vm.uiState.value.schools.isEmpty())
        assertEquals("Belum ada sekolah yang terdaftar", vm.uiState.value.schoolsError)
    }

    // ---- the school signed into last ----

    @Test
    fun `the picker opens on the school this device signed into last`() = runTest {
        session.storedBaseUrl = expectedDomain

        val vm = startedViewModel()

        assertEquals(expectedDomain, vm.uiState.value.selectedSchool?.baseUrl)
    }

    @Test
    fun `a sign-out leaves that school selected, because the base url outlives the session`() = runTest {
        session.storedBaseUrl = expectedDomain
        session.storedToken = "old-session"
        session.clearSession()

        val vm = startedViewModel()

        assertEquals(
            "AuthPreferences.clear keeps school_base_url so the next launch knows where to go",
            expectedDomain,
            vm.uiState.value.selectedSchool?.baseUrl,
        )
    }

    @Test
    fun `a school that is no longer listed leaves nothing selected`() = runTest {
        session.storedBaseUrl = "https://sims.sman9samarinda.sch.id/"

        val vm = startedViewModel()

        assertNull(
            "a host that is gone from the list must not be preselected into a dead sign-in",
            vm.uiState.value.selectedSchool,
        )
    }

    @Test
    fun `a choice made in this session survives a retry`() = runTest {
        if (BuildConfig.IS_DEVELOPMENT) return@runTest

        session.storedBaseUrl = expectedDomain
        val vm = startedViewModel()
        val added = directorySchool(
            npsn = "30401067",
            name = "SMAN 2 Samarinda",
            baseUrl = "https://sims.sman2samarinda.sch.id/",
        )
        schools.answer = { Resource.Success(listOf(directorySchool(), added)) }
        vm.selectSchool(vm.uiState.value.schools.first { it.npsn == directorySchool().npsn })

        vm.retryLoadSchools()
        advanceUntilIdle()

        assertEquals(directorySchool().npsn, vm.uiState.value.selectedSchool?.npsn)
    }

    @Test
    fun `the list names only a server this build can actually reach`() = runTest {
        val vm = startedViewModel()
        val offered = vm.uiState.value.schools

        if (BuildConfig.IS_DEVELOPMENT) {
            // Both are servers DynamicBaseUrlInterceptor rewrites the host to; the production
            // server is deliberately absent, and neither entry may be left without a host.
            assertEquals(
                listOf(BuildConfig.STAGING_BASE_URL, BuildConfig.LOCAL_BASE_URL),
                offered.map { it.baseUrl },
            )
            assertTrue(offered.none { it.baseUrl.isBlank() })
            assertTrue(offered.none { it.baseUrl == "https://sims.sman1samarinda.sch.id/" })
        } else {
            // The sheet filters this same list by name, so an entry that is not here cannot be
            // searched up either. Before AND-130 every user on Play was offered the staging server,
            // and nothing the ViewModel adds of its own may put it back next to the directory's.
            assertEquals(
                "production shows the directory's list and nothing else",
                listOf(directorySchool().baseUrl),
                offered.map { it.baseUrl },
            )
            assertTrue(
                "com.simsdig.app must not offer the staging server to a real user",
                offered.none { it.name.contains("staging", ignoreCase = true) },
            )
            assertTrue(offered.none { it.baseUrl.contains("staging", ignoreCase = true) })
        }
    }

    @Test
    fun `picking a school holds it in state and closes the list, without touching the host yet`() = runTest {
        val vm = startedViewModel()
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
        val vm = startedViewModel()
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
        val vm = startedViewModel()
        vm.openSchoolList()
        vm.updateSearchQuery("staging")
        vm.closeSchoolList()
        assertEquals("", vm.uiState.value.searchQuery)

        vm.openSchoolList()

        assertTrue(vm.uiState.value.showSchoolListSheet)
        assertEquals("", vm.uiState.value.searchQuery)
    }


    // ---- opening the browser ----

    @Test
    fun `signing in points the client at the school and hands the browser its authorize URL`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))

        vm.signIn()
        advanceUntilIdle()

        assertEquals(
            "the discovery document is read from the school, so the host has to be set first",
            expectedDomain,
            SchoolProvider.getCurrentBaseUrl(),
        )
        val opened = effects.filterIsInstance<SchoolSelectionEffect.OpenSignInPage>().single()
        assertTrue(opened.url.startsWith("https://sims.sman1samarinda.sch.id/api/auth/oauth2/authorize"))
        assertTrue("the client id is fixed on every school", opened.url.contains("client_id=android"))
        assertTrue("S256 is the only method the server accepts", opened.url.contains("code_challenge_method=S256"))
        assertTrue("no refresh token is minted without offline_access", opened.url.contains("offline_access"))
    }

    /**
     * The verifier has to be on disk before the browser is opened, not after: the app is an
     * ordinary background app while the tab is up, and one Android kills mid-sign-in comes back to
     * a callback it could not otherwise exchange.
     */
    @Test
    fun `what the browser holds the other half of is written before the tab opens`() = runTest {
        val vm = startedViewModel()
        record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))

        vm.signIn()
        advanceUntilIdle()

        val held = pending.stored
        assertEquals(expectedDomain, held?.baseUrl)
        assertTrue(
            "43 characters is the shortest verifier RFC 7636 allows",
            (held?.codeVerifier?.length ?: 0) >= 43,
        )

        val savedAt = journal.indexOf("savePendingAuthorization")
        val openedAt = journal.indexOfFirst { it.startsWith("effect:OpenSignInPage") }
        assertTrue("nothing was written down — the log reads $journal", savedAt >= 0)
        assertTrue("the tab never opened — the log reads $journal", openedAt >= 0)
        assertTrue("the verifier has to outlive the process — the log reads $journal", savedAt < openedAt)
    }

    /**
     * Choosing and binding the browser can take a moment (SG-222). A button that is live again in
     * that moment invites a second tap, whose authorization would replace the one the first tab is
     * about to carry, so the spinner holds until the screen says the tab is up.
     */
    @Test
    fun `the spinner holds until the screen reports the tab open`() = runTest {
        val vm = startedViewModel()
        record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))

        vm.signIn()
        advanceUntilIdle()
        assertTrue("the browser has not been opened yet", vm.uiState.value.isLoading)

        vm.onSignInPageOpened()

        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `with no screen to open the tab the spinner does not hang`() = runTest {
        val vm = startedViewModel()
        vm.selectSchool(theSchool(vm))

        vm.signIn()
        advanceUntilIdle()

        assertFalse("nothing will report back on a tab nobody was asked to open", vm.uiState.value.isLoading)
    }

    @Test
    fun `signing in without a school opens nothing and asks for one`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)

        vm.signIn()
        advanceUntilIdle()

        assertEquals("Pilih sekolah dulu untuk masuk", vm.uiState.value.errorMessage)
        assertTrue(effects.isEmpty())
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertNull(pending.stored)
    }

    /**
     * A school whose server has not been upgraded yet. Opening a browser at nothing would leave the
     * user staring at a 404 they cannot act on, so the picker says so and gives the host back.
     */
    @Test
    fun `a school with no oauth endpoints is reported instead of opening a browser`() = runTest {
        oauth.endpointsAnswer = { Resource.Error("Terjadi kesalahan: 404") }
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))

        vm.signIn()
        advanceUntilIdle()

        assertEquals("Terjadi kesalahan: 404", vm.uiState.value.errorMessage)
        assertTrue(effects.filterIsInstance<SchoolSelectionEffect.OpenSignInPage>().isEmpty())
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertFalse(vm.uiState.value.isLoading)
    }

    // ---- the line under the button ----
    //
    // Since SG-95 there is no toast: everything this screen has to say is `errorMessage`, drawn on
    // one line inside the card, and it stays until the next attempt replaces or clears it.

    @Test
    fun `a device with no browser is told on the same line as everything else`() = runTest {
        val vm = startedViewModel()
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()

        vm.showError("Tidak ada browser untuk membuka halaman masuk")

        assertEquals("Tidak ada browser untuk membuka halaman masuk", vm.uiState.value.errorMessage)
        assertFalse("nothing is in flight once the browser could not be opened", vm.uiState.value.isLoading)
    }

    @Test
    fun `the message this screen was sent with lands on that line`() = runTest {
        val vm = startedViewModel()

        vm.showArrivalMessage("Sesi telah berakhir, silakan login kembali")

        assertEquals("Sesi telah berakhir, silakan login kembali", vm.uiState.value.errorMessage)
    }

    /**
     * The screen hands the navigation argument over on every recomposition of its arguments, a
     * rotation included. Shown twice, the session-expiry line would come back after the user had
     * already tried again and been told something else.
     */
    @Test
    fun `the message this screen was sent with is shown once, not again after a rotation`() = runTest {
        val vm = startedViewModel()
        vm.showArrivalMessage("Sesi telah berakhir, silakan login kembali")
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()
        assertNull("the attempt cleared it", vm.uiState.value.errorMessage)

        vm.showArrivalMessage("Sesi telah berakhir, silakan login kembali")

        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `the next attempt clears whatever the last one left on the line`() = runTest {
        val vm = startedViewModel()
        vm.showError("Tidak ada browser untuk membuka halaman masuk")
        vm.selectSchool(theSchool(vm))

        vm.signIn()
        advanceUntilIdle()

        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `a refused sign-in's message is gone once the browser is opened again`() = runTest {
        val vm = startedViewModel()
        record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()
        callbacks.emit("${OAuthAuthorization.REDIRECT_URI}?error=access_denied&state=${pending.stored!!.state}")
        advanceUntilIdle()
        assertEquals("Proses masuk dibatalkan", vm.uiState.value.errorMessage)

        vm.signIn()
        advanceUntilIdle()

        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `a later message replaces the earlier one instead of stacking`() = runTest {
        val vm = startedViewModel()
        vm.showArrivalMessage("Sesi telah berakhir, silakan login kembali")

        vm.signIn()
        advanceUntilIdle()

        assertEquals("Pilih sekolah dulu untuk masuk", vm.uiState.value.errorMessage)
    }

    // ---- coming back from the browser ----

    @Test
    fun `the code is exchanged and the school is written before Home is announced`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()
        val verifier = pending.stored!!.codeVerifier

        callbacks.emit(callbackUrl())
        advanceUntilIdle()

        assertEquals(
            "the code is exchanged with the verifier this device kept to itself",
            listOf("one-time-code" to verifier),
            oauth.exchanges.toList(),
        )
        assertEquals("access-1", tokens.stored?.accessToken)
        assertEquals(expectedDomain, session.storedBaseUrl)
        assertTrue(vm.uiState.value.isLoggedIn)
        assertTrue(effects.contains(SchoolSelectionEffect.NavigateToHome))
        // A process killed between the two writes must not leave this school's tokens filed under
        // the school signed into before it.
        assertHappensBefore(journal, "clearTokens", "saveBaseUrl")
        assertHappensBefore(journal, "saveBaseUrl", "saveTokens")
        assertHappensBefore(journal, "saveTokens", "effect:${SchoolSelectionEffect.NavigateToHome}")
    }

    /**
     * Anyone can send this device to the callback link. A forged one carrying the wrong `state` is
     * dropped without being exchanged — and without cancelling the sign-in that is genuinely in
     * flight, which is why what is pending survives it.
     */
    @Test
    fun `a callback carrying somebody else's state is ignored, and the real one still works`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()

        callbacks.emit(callbackUrl(code = "forged", state = "not-the-state-we-sent"))
        advanceUntilIdle()

        assertTrue("a forged callback must not be exchanged", oauth.exchanges.isEmpty())
        assertFalse(vm.uiState.value.isLoggedIn)
        assertNull(vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(effects.none { it is SchoolSelectionEffect.NavigateToHome })

        callbacks.emit(callbackUrl())
        advanceUntilIdle()

        assertEquals("the real callback is still accepted", 1, oauth.exchanges.size)
        assertTrue(vm.uiState.value.isLoggedIn)
    }

    @Test
    fun `a callback with nothing in flight is ignored`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)

        callbacks.emit(callbackUrl(state = "some-state"))
        advanceUntilIdle()

        assertTrue(oauth.exchanges.isEmpty())
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `a user who backed out in the browser is told, and stays on the picker`() = runTest {
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()
        val state = pending.stored!!.state

        callbacks.emit("${OAuthAuthorization.REDIRECT_URI}?error=access_denied&state=$state")
        advanceUntilIdle()

        assertEquals("Proses masuk dibatalkan", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoggedIn)
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertTrue(effects.none { it is SchoolSelectionEffect.NavigateToHome })
        assertNull("a refused request is finished, not waiting", pending.stored)
    }

    @Test
    fun `an exchange the server refuses surfaces its message and stores nothing`() = runTest {
        oauth.exchangeAnswer = { Resource.Error("Proses masuk sudah kedaluwarsa, silakan coba lagi") }
        val vm = startedViewModel()
        record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()

        callbacks.emit(callbackUrl())
        advanceUntilIdle()

        assertEquals("Proses masuk sudah kedaluwarsa, silakan coba lagi", vm.uiState.value.errorMessage)
        assertNull(tokens.stored)
        assertFalse(vm.uiState.value.isLoggedIn)
    }

    /**
     * The code is spent the moment it is sent. Retrying it would not recover this sign-in — the
     * server refuses a reused code and deletes what it already issued for it — so what is pending
     * is cleared before the exchange, not after it succeeds.
     */
    @Test
    fun `a failed exchange leaves no code to be replayed`() = runTest {
        oauth.exchangeAnswer = { Resource.Error("Gagal menyelesaikan proses masuk") }
        val vm = startedViewModel()
        record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()

        callbacks.emit(callbackUrl())
        advanceUntilIdle()

        assertNull(pending.stored)
        assertHappensBefore(journal, "clearPendingAuthorization", "exchangeCode")
    }

    // ---- what a completed sign-in leaves behind ----

    @Test
    fun `the identity behind the session is read and stored`() = runTest {
        val vm = startedViewModel()
        record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()

        callbacks.emit(callbackUrl())
        advanceUntilIdle()

        val identity = session.savedIdentities.single()
        assertEquals("user-1", identity.userId)
        assertEquals("Budi Santoso", identity.userName)
        assertEquals("STUDENT", identity.userType)
    }

    /**
     * The session exists as soon as the tokens are stored. A profile call that fails on a flaky
     * connection is not a reason to throw it away and send the user back to the picker.
     */
    @Test
    fun `a profile read that fails still leaves the user signed in`() = runTest {
        users.answer = { Resource.Error("Masalah koneksi internet") }
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()

        callbacks.emit(callbackUrl())
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoggedIn)
        assertTrue(effects.contains(SchoolSelectionEffect.NavigateToHome))
        assertEquals("access-1", tokens.stored?.accessToken)
    }

    @Test
    fun `the device is registered for push once, and only after the tokens are stored`() = runTest {
        val vm = startedViewModel()
        record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()

        callbacks.emit(callbackUrl())
        advanceUntilIdle()

        assertEquals(1, push.signedInCalls)
        assertEquals(1, push.registrationsSent)
        assertHappensBefore(journal, "saveTokens", "registerPushToken")
    }

    @Test
    fun `no fcm token to register still leaves the user signed in and on their way Home`() = runTest {
        push.hasFcmToken = false
        val vm = startedViewModel()
        val effects = record(vm.effect, journal)
        vm.selectSchool(theSchool(vm))
        vm.signIn()
        advanceUntilIdle()

        callbacks.emit(callbackUrl())
        advanceUntilIdle()

        assertEquals(1, push.signedInCalls)
        assertEquals(0, push.registrationsSent)
        assertTrue(effects.contains(SchoolSelectionEffect.NavigateToHome))
    }
}
