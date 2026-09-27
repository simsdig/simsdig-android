package com.android.feature.profile.ui.main

import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.oauth.OAuthSessionManager
import com.android.core.common.session.SignOutUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.model.UserType
import com.android.feature.profile.FakePushTokenLifecycle
import com.android.feature.profile.FakeUserRepository
import com.android.feature.profile.currentUser
import com.android.feature.profile.generalUser
import com.android.feature.profile.record
import com.android.feature.profile.studentProfile
import com.android.feature.profile.teacherProfile
import com.android.feature.profile.userInfo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val users = FakeUserRepository()
    /**
     * The OAuth session, mocked rather than faked: what a sign-out has to do to it — hand the
     * refresh token back and drop the pair — is [OAuthSessionManager]'s own business and is pinned
     * in :core:common. What matters here is that confirming is what calls it, and cancelling is
     * not.
     */
    private val oauthSession = mockk<OAuthSessionManager>(relaxed = true)
    private val push = FakePushTokenLifecycle()
    private val session = mockk<SessionRepository>(relaxed = true)
    private val storedProfileImage = MutableStateFlow<String?>(null)
    private val ability = MutableStateFlow(Ability.EMPTY)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { session.getUserProfileFlow() } returns storedProfileImage
        every { session.getAbilityFlow() } returns ability
        coEvery { session.getCachedUserName() } returns "Budi Santoso"
        coEvery { session.getCachedUserEmail() } returns "budi@sman1samarinda.sch.id"
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        SchoolProvider.setCurrentBaseUrl(null)
    }

    // ---- what the header shows ----

    @Test
    fun `the header comes from the cached session and the subtitle from the user API`() = runTest {
        val vm = loaded()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Budi Santoso", state.userName)
        assertEquals("budi@sman1samarinda.sch.id", state.userEmail)
        assertEquals("NISN 0051234567 · Siswa", state.identityLine)
        assertNull(state.error)
    }

    @Test
    fun `a teacher is identified by NIP and a general account by its email`() = runTest {
        users.currentUserAnswer = {
            Resource.Success(currentUser(profile = teacherProfile(), type = UserType.TEACHER))
        }
        assertEquals("NIP 198503022010012001 · Guru", loaded().uiState.value.identityLine)

        users.currentUserAnswer = { Resource.Success(generalUser()) }
        assertEquals("budi@sman1samarinda.sch.id", loaded().uiState.value.identityLine)
    }

    @Test
    fun `a student with no NISN on file is still a student`() = runTest {
        users.currentUserAnswer = { Resource.Success(currentUser(profile = studentProfile(nisn = null))) }

        assertEquals("Siswa", loaded().uiState.value.identityLine)
    }

    @Test
    fun `an unreadable session is an error on the screen`() = runTest {
        coEvery { session.getCachedUserName() } throws IllegalStateException("DataStore corrupt")

        val vm = loaded()

        assertEquals("DataStore corrupt", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("the API is never reached once the cached read blew up", 0, users.currentUserCalls.size)
    }

    /**
     * The subtitle is the only thing the API read feeds, and it is filled after the header is
     * already on screen — a failure there must not replace a working header with an error page.
     */
    @Test
    fun `a failed subtitle read leaves the header intact`() = runTest {
        users.currentUserAnswer = { Resource.Error("Masalah koneksi internet") }

        val vm = loaded()

        assertEquals("Budi Santoso", vm.uiState.value.userName)
        assertEquals("", vm.uiState.value.identityLine)
        assertNull("a missing subtitle is not an error screen", vm.uiState.value.error)
    }

    @Test
    fun `a subtitle read that throws is swallowed the same way`() = runTest {
        users.currentUserAnswer = { throw IllegalStateException("boom") }

        val vm = loaded()

        assertEquals("Budi Santoso", vm.uiState.value.userName)
        assertEquals("", vm.uiState.value.identityLine)
        assertNull(vm.uiState.value.error)
    }

    // ---- the avatar ----

    @Test
    fun `a photo uploaded from the edit form appears without leaving the tab`() = runTest {
        val vm = loaded()
        assertNull(vm.uiState.value.userProfileImage)

        storedProfileImage.value = "uploads/budi.jpg"
        advanceUntilIdle()
        assertEquals("https://cdn01-sgp.janjianaja.net/uploads/budi.jpg", vm.uiState.value.userProfileImage)

        storedProfileImage.value = "https://cdn01-sgp.janjianaja.net/uploads/budi.jpg"
        advanceUntilIdle()
        assertEquals(
            "an absolute URL is already the asset URL",
            "https://cdn01-sgp.janjianaja.net/uploads/budi.jpg",
            vm.uiState.value.userProfileImage,
        )

        storedProfileImage.value = null
        advanceUntilIdle()
        assertNull(vm.uiState.value.userProfileImage)
    }

    // ---- refresh ----

    @Test
    fun `pulling to refresh goes past the cache`() = runTest {
        val vm = loaded()
        assertEquals(listOf(false), users.currentUserCalls)

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(false, true), users.currentUserCalls)
    }

    // ---- the menu ----

    @Test
    fun `every menu row emits the navigation it is labelled with`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onSettingsClick()
        vm.onEditProfileClick()
        vm.onChangePasswordClick()
        vm.onAttendanceHistoryClick()
        vm.onLetterListClick()
        vm.onPrivacyPolicyClick()
        vm.onTermsConditionsClick()
        advanceUntilIdle()

        assertEquals(
            listOf(
                ProfileEffect.NavigateToSettings,
                ProfileEffect.NavigateToEditProfile,
                ProfileEffect.NavigateToChangePassword,
                ProfileEffect.NavigateToAttendanceHistory,
                ProfileEffect.NavigateToLetterList,
                ProfileEffect.NavigateToPrivacyPolicy,
                ProfileEffect.NavigateToTermsConditions,
            ),
            effects,
        )
    }

    @Test
    fun `the notification row says so rather than navigating nowhere`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onNotificationClick()
        advanceUntilIdle()

        assertEquals(ProfileEffect.ShowToast("Fitur Segera Hadir"), effects.single())
    }

    // ---- logout ----

    @Test
    fun `logout asks first, and dismissing it changes nothing`() = runTest {
        val vm = loaded()

        vm.onLogoutClick()
        assertTrue(vm.uiState.value.showLogoutDialog)

        vm.onDismissLogoutDialog()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showLogoutDialog)
        coVerify(exactly = 0) { oauthSession.signOut() }
        coVerify(exactly = 0) { session.clearSession() }
    }

    /**
     * The session has to be gone by the time login is shown. A token or a cached name surviving
     * here is the next person to sign in on this device reading the previous one's data.
     */
    @Test
    fun `confirming logout clears the session before navigating to login`() = runTest {
        SchoolProvider.setCurrentBaseUrl("https://sman1samarinda.simsdig.id/")
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onLogoutClick()
        vm.onConfirmLogout()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showLogoutDialog)
        coVerify(exactly = 1) { oauthSession.signOut() }
        assertEquals("the device token is deleted while the bearer is still valid", 1, push.signedOutCalls)
        assertEquals("the cached user must not outlive the session", 1, users.cacheCleared)
        coVerify(exactly = 1) { session.clearSession() }
        // The school outlives the session on purpose (SG-4): the picker preselects it next time.
        coVerify(exactly = 0) { session.clearBaseUrl() }
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertEquals(listOf(ProfileEffect.NavigateToLogin), effects)
        assertFalse(vm.uiState.value.isLoggingOut)
    }

    @Test
    fun `a session that fails to clear is cleared again and still ends at login`() = runTest {
        var attempts = 0
        coEvery { session.clearSession() } answers {
            if (attempts++ == 0) throw IllegalStateException("DataStore write failed")
        }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onConfirmLogout()
        advanceUntilIdle()

        assertEquals("the retry is the whole point of the catch", 2, attempts)
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertEquals(ProfileEffect.NavigateToLogin, effects.first())
        assertTrue(
            effects.any { it is ProfileEffect.ShowToast && it.message.contains("DataStore write failed") },
        )
        assertFalse(vm.uiState.value.isLoggingOut)
    }

    // ---- the attendance row (SG-108) ----

    @Test
    fun `the attendance history row follows the literal submit attendance grant`() = runTest {
        val vm = loaded()
        assertFalse(vm.uiState.value.canSubmitAttendance)

        ability.value = Ability.from(listOf("submit:attendance"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canSubmitAttendance)

        // Revoked on the web: the row goes with it, without a re-login.
        ability.value = Ability.EMPTY
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canSubmitAttendance)
    }

    @Test
    fun `a manage grant alone does not show the attendance history row`() = runTest {
        // KB SG-A-12, Pelaku: manage:all and manage:attendance administer attendance, they do not owe it.
        ability.value = Ability.from(listOf("manage:all", "manage:attendance"))

        assertFalse(loaded().uiState.value.canSubmitAttendance)
    }

    // ---- helpers ----

    private fun TestScope.loaded(): ProfileViewModel {
        val vm = ProfileViewModel(
            sessionRepository = session,
            signOutUseCase = SignOutUseCase(oauthSession, users, push),
            getCurrentUserUseCase = GetCurrentUserUseCase(users),
        )
        advanceUntilIdle()
        return vm
    }
}
