package com.android.coreapp.ui.screen.home

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.user.model.UserType
import com.android.coreapp.HomeViewModelHarness
import com.android.coreapp.homeTest
import com.android.coreapp.currentUser
import com.android.coreapp.resetProcessWideState
import com.android.coreapp.silenceAndroidLog
import com.android.coreapp.startHome
import io.mockk.coVerify
import io.mockk.coEvery
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * What the session read on entering Beranda is allowed to decide.
 *
 * It reads `GET api/users/me` through `SyncSessionUseCase` since SG-4 — `/api/auth/get-session`
 * answers 401 to an OAuth access token — but the decision it feeds is unchanged, and so is the trap
 * the whole file circles: **`validateSession()` returns `true` on a failed refresh** whenever a
 * credential is still stored, so the screen carries on, the user type is re-fetched and the release
 * note is spent, and only an error with *nothing* stored is a session expiry. The thrown arm
 * repeats the same test, so a use case that blows up is indistinguishable from one that answers
 * `Resource.Error`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = HomeViewModelHarness()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        resetProcessWideState()
        unmockkAll()
    }

    private fun logins() = harness.effects.filterIsInstance<HomeEffect.NavigateToLogin>()

    // ---- Resource.Success with a user ----

    /**
     * Writing the identity and the permission list is `SyncSessionUseCase`'s job, and is pinned
     * where it lives. What Beranda owes is the header and the verdict.
     */
    @Test
    fun `a valid session reaches the header and counts as valid`() = harness.homeTest {
        val vm = startHome(harness)

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isSessionValid)
        assertEquals("Fauzan", state.userName)
        assertEquals("fauzan@sman1samarinda.sch.id", state.userEmail)
        assertTrue(logins().isEmpty())
    }

    // ---- Resource.Error ----

    @Test
    fun `a failed refresh with a token still standing is treated as a success`() = harness.homeTest {
        harness.sessionAnswer = { Resource.Error("Unauthorized") }

        val vm = startHome(harness)

        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.isSessionValid)
        assertTrue(logins().isEmpty())
        coVerify(exactly = 0) { harness.sessionRepository.clearSession() }
        // The path that spends the release note.
        verify { harness.getCurrentUserUseCase(any()) }
        coVerify { harness.authPreferences.getWhatsNewSeenVersion() }
    }

    @Test
    fun `a failed refresh with no token expires the session and names the reason`() = harness.homeTest {
        harness.sessionAnswer = { Resource.Error("Unauthorized") }
        coEvery { harness.sessionRepository.getToken() } returns null

        val vm = startHome(harness)

        coVerify { harness.sessionRepository.clearSession() }
        assertFalse(vm.uiState.value.isSessionValid)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(listOf(HomeEffect.NavigateToLogin("Sesi Anda Telah Berakhir")), logins())
        verify(exactly = 0) { harness.getCurrentUserUseCase(any()) }
        coVerify(exactly = 0) { harness.authPreferences.getWhatsNewSeenVersion() }
    }

    /** An empty string is a missing token too — `isNullOrEmpty`, not `== null`. */
    @Test
    fun `an empty token counts as no token at all`() = harness.homeTest {
        harness.sessionAnswer = { Resource.Error("Unauthorized") }
        coEvery { harness.sessionRepository.getToken() } returns ""

        startHome(harness)

        assertEquals(listOf(HomeEffect.NavigateToLogin("Sesi Anda Telah Berakhir")), logins())
    }

    // ---- the thrown arm, which must match the error arm ----

    @Test
    fun `a session check that throws behaves as an error does — with a token`() = harness.homeTest {
        harness.sessionAnswer = { throw IllegalStateException("socket closed") }

        val vm = startHome(harness)

        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.isSessionValid)
        assertTrue(logins().isEmpty())
        verify { harness.getCurrentUserUseCase(any()) }
    }

    @Test
    fun `a session check that throws behaves as an error does — with none`() = harness.homeTest {
        harness.sessionAnswer = { throw IllegalStateException("socket closed") }
        coEvery { harness.sessionRepository.getToken() } returns null

        val vm = startHome(harness)

        coVerify { harness.sessionRepository.clearSession() }
        assertFalse(vm.uiState.value.isSessionValid)
        assertEquals(listOf(HomeEffect.NavigateToLogin("Sesi Anda Telah Berakhir")), logins())
    }

    /**
     * The `else ->` arm. Neither success nor error answers `false`, which stops the sync without
     * expiring anything — and, like the null-user case, without lowering the spinner.
     */
    @Test
    fun `a session answer that is neither success nor error stops the sync silently`() = harness.homeTest {
        harness.sessionAnswer = { Resource.Loading() }

        val vm = startHome(harness)

        assertTrue(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.isSessionValid)
        assertTrue(logins().isEmpty())
        verify(exactly = 0) { harness.getCurrentUserUseCase(any()) }
        coVerify(exactly = 0) { harness.authPreferences.getWhatsNewSeenVersion() }
    }

    // ---- the user type, read after the session is known good ----

    @Test
    fun `the fetched user type is cached and shown`() = harness.homeTest {
        harness.currentUserAnswer = { flowOf(Resource.Success(currentUser(UserType.TEACHER))) }

        val vm = startHome(harness)

        coVerify { harness.sessionRepository.saveUserType("TEACHER") }
        assertEquals(UserType.TEACHER, vm.uiState.value.userType)
    }

    @Test
    fun `a failed user-type read leaves the cached one showing`() = harness.homeTest {
        harness.currentUserAnswer = { flowOf(Resource.Error("500")) }

        val vm = startHome(harness)

        coVerify(exactly = 0) { harness.sessionRepository.saveUserType(any()) }
        assertEquals(UserType.STUDENT, vm.uiState.value.userType)
    }

    @Test
    fun `a user-type read that throws is swallowed rather than taking the screen down`() = harness.homeTest {
        harness.currentUserAnswer = { throw IllegalStateException("boom") }

        val vm = startHome(harness)

        assertEquals(UserType.STUDENT, vm.uiState.value.userType)
    }

    // ---- observeAbility ----

    @Test
    fun `the attendance widget follows the permission list, in both directions`() = harness.homeTest {
        val vm = startHome(harness)
        assertFalse(vm.uiState.value.canSubmitAttendance)

        harness.abilityFlow.value = Ability.from(listOf("submit:attendance"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canSubmitAttendance)

        // A grant revoked on the web disappears here without a re-login.
        harness.abilityFlow.value = Ability.EMPTY
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canSubmitAttendance)
    }

    /**
     * KB SG-A-12, Pelaku: the Presensi menu follows the literal `submit:attendance`, and
     * `manage:attendance` and `manage:all` deliberately do not cover it — an admin runs attendance
     * on the web without owing any themselves.
     */
    @Test
    fun `the manage wildcards do not open the attendance widget`() = harness.homeTest {
        val vm = startHome(harness)

        harness.abilityFlow.value = Ability.from(listOf("manage:all"))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canSubmitAttendance)

        harness.abilityFlow.value = Ability.from(listOf("manage:attendance"))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canSubmitAttendance)

        // An admin who also has to do attendance holds the literal grant beside the wildcard.
        harness.abilityFlow.value = Ability.from(listOf("manage:all", "submit:attendance"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canSubmitAttendance)
    }

    // ---- observeUserProfile, the only writer of userProfile ----

    @Test
    fun `a relative avatar path is prefixed and an absolute one is left alone`() = harness.homeTest {
        val vm = startHome(harness)

        harness.userProfileFlow.value = "avatar/user-1.png"
        advanceUntilIdle()
        assertEquals("https://cdn01-sgp.janjianaja.net/avatar/user-1.png", vm.uiState.value.userProfile)

        harness.userProfileFlow.value = "https://cdn.example.com/other.png"
        advanceUntilIdle()
        assertEquals("https://cdn.example.com/other.png", vm.uiState.value.userProfile)

        harness.userProfileFlow.value = null
        advanceUntilIdle()
        assertNull(vm.uiState.value.userProfile)
    }

    /**
     * The session carries `user.image`, and `validateSession` deliberately does not write it into
     * the state — it hands it to `saveSession` and lets the flow bring it back. Reading it here
     * instead is what left Beranda showing the previous photo after an upload.
     */
    @Test
    fun `the session's image never reaches the state except through the flow`() = harness.homeTest {
        val vm = startHome(harness)

        assertNull(vm.uiState.value.userProfile)
    }

    // ---- loadUserData ----

    /**
     * …and the cached type stands until it does. `getDataCurrentUser()` is the only other writer of
     * `userType`, so it is held off here — a network answer would overwrite the cache, which is the
     * point of fetching it.
     */
    @Test
    fun `the header is filled from the cache before the network answers`() = harness.homeTest {
        coEvery { harness.sessionRepository.getCachedUserType() } returns "STAFF"
        harness.sessionAnswer = { Resource.Error("offline") }
        harness.currentUserAnswer = { flowOf(Resource.Error("offline")) }

        val vm = startHome(harness)

        assertEquals("Fauzan", vm.uiState.value.userName)
        assertEquals("fauzan@sman1samarinda.sch.id", vm.uiState.value.userEmail)
        assertEquals(UserType.STAFF, vm.uiState.value.userType)
    }

    @Test
    fun `a cache read that throws leaves the header empty rather than crashing`() = harness.homeTest {
        coEvery { harness.sessionRepository.getCachedUserName() } throws RuntimeException("datastore")
        harness.sessionAnswer = { Resource.Error("offline") }

        val vm = startHome(harness)

        assertEquals("", vm.uiState.value.userName)
        assertEquals("", vm.uiState.value.userEmail)
    }

    @Test
    fun `LoadUserData re-reads the cache`() = harness.homeTest {
        harness.sessionAnswer = { Resource.Error("offline") }
        val vm = startHome(harness)

        coEvery { harness.sessionRepository.getCachedUserName() } returns "Nama Baru"
        vm.onEvent(HomeEvent.LoadUserData)
        advanceUntilIdle()

        assertEquals("Nama Baru", vm.uiState.value.userName)
    }

    /** An unrecognised cached type is not an error — it degrades to the neutral one. */
    @Test
    fun `an unknown cached user type reads as GENERAL`() = harness.homeTest {
        coEvery { harness.sessionRepository.getCachedUserType() } returns "PARENT"
        harness.sessionAnswer = { Resource.Error("offline") }
        harness.currentUserAnswer = { flowOf(Resource.Error("offline")) }

        val vm = startHome(harness)

        assertEquals(UserType.GENERAL, vm.uiState.value.userType)
    }

    @Test
    fun `the ability flow is subscribed once, from init`() = harness.homeTest {
        startHome(harness)

        verify(exactly = 1) { harness.sessionRepository.getAbilityFlow() }
        verify(exactly = 1) { harness.sessionRepository.getUserProfileFlow() }
    }

    @Test
    fun `the state starts out with nothing loaded and the session assumed good`() {
        val state = HomeUiState()

        assertFalse(state.isLoading)
        assertTrue(state.isSessionValid)
        assertEquals(UserType.GENERAL, state.userType)
        assertEquals("SIMSDIG", state.appShortName)
        assertNull(state.whatsNew)
        assertTrue(state.todaySchedule.isEmpty())
        assertTrue(state.announcements.isEmpty())
    }
}
