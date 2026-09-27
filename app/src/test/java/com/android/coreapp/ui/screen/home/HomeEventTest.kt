package com.android.coreapp.ui.screen.home

import com.android.core.common.SchoolProvider
import com.android.core.designsystem.components.toast.ToastType
import com.android.coreapp.HomeViewModelHarness
import com.android.coreapp.homeTest
import com.android.coreapp.resetProcessWideState
import com.android.coreapp.silenceAndroidLog
import com.android.coreapp.startHome
import com.android.coreapp.ui.navigation.Screen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
 * Every arm of `onEvent`, judged by what leaves the effect channel.
 *
 * Two of them are easy to get subtly wrong and impossible to notice: the two home widgets navigate
 * straight to their routes, bypassing `MenuGridSection`'s permission filter, so `OnMenuClick`
 * re-checks the gate itself — and `OnSettingsClick`/`OnSeeAllAnnouncements` are `NavigateToTab`,
 * not `NavigateTo`, because the root controller is already sitting on the dashboard and
 * re-navigating there restores the saved inner back stack instead of honouring the new tab.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeEventTest {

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

    /** Only what a tap raised: `init`'s own effects, if any, are already in the list. */
    private fun effectsAfter(mark: Int) = harness.effects.drop(mark)

    // ---- the two gated widgets ----

    @Test
    fun `the attendance widget re-checks its permission and refuses in words`() = harness.homeTest {
        coEvery { harness.sessionRepository.getPermissions() } returns emptyList()
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnMenuClick(Screen.Attendance.route))
        advanceUntilIdle()

        assertEquals(
            listOf(
                HomeEffect.ShowToast(
                    "Anda tidak memiliki akses ke fitur Presensi",
                    ToastType.WARNING,
                ),
            ),
            effectsAfter(mark),
        )
    }

    @Test
    fun `the attendance widget opens for a holder of the grant`() = harness.homeTest {
        coEvery { harness.sessionRepository.getPermissions() } returns listOf("submit:attendance")
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnMenuClick(Screen.Attendance.route))
        advanceUntilIdle()

        assertEquals(listOf(HomeEffect.NavigateTo(Screen.Attendance.route)), effectsAfter(mark))
    }

    /**
     * `manage:attendance` is a CASL wildcard, but KB SG-A-12 keeps it out of the Presensi menu on
     * purpose: only the literal `submit:attendance` owes attendance.
     */
    @Test
    fun `a manage grant alone is refused at the attendance widget`() = harness.homeTest {
        coEvery { harness.sessionRepository.getPermissions() } returns listOf("manage:attendance", "manage:all")
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnMenuClick(Screen.Attendance.route))
        advanceUntilIdle()

        assertEquals(
            listOf(HomeEffect.ShowToast("Anda tidak memiliki akses ke fitur Presensi", ToastType.WARNING)),
            effectsAfter(mark)
        )
    }

    /**
     * `GET /api/schedules` has no ability gate, so Jadwal is deliberately absent from
     * `WIDGET_GATES` and opens for a user holding nothing at all.
     */
    @Test
    fun `an ungated widget navigates whatever the permission list says`() = harness.homeTest {
        coEvery { harness.sessionRepository.getPermissions() } returns emptyList()
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnMenuClick(Screen.Jadwal.route))
        advanceUntilIdle()

        assertEquals(listOf(HomeEffect.NavigateTo(Screen.Jadwal.route)), effectsAfter(mark))
    }

    @Test
    fun `a route with no gate at all is never asked about permissions`() = harness.homeTest {
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnMenuClick(Screen.StudentCard.route))
        advanceUntilIdle()

        assertEquals(listOf(HomeEffect.NavigateTo(Screen.StudentCard.route)), effectsAfter(mark))
        coVerify(exactly = 0) { harness.sessionRepository.getPermissions() }
    }

    // ---- tab switches, which are not route navigations ----

    @Test
    fun `settings switches tab rather than pushing a destination`() = harness.homeTest {
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnSettingsClick)
        advanceUntilIdle()

        assertEquals(listOf(HomeEffect.NavigateToTab(Screen.Profile.route)), effectsAfter(mark))
    }

    @Test
    fun `see-all announcements switches tab rather than pushing a destination`() = harness.homeTest {
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnSeeAllAnnouncements)
        advanceUntilIdle()

        assertEquals(
            listOf(HomeEffect.NavigateToTab(Screen.AnnouncementList.route)),
            effectsAfter(mark),
        )
    }

    // ---- the rest ----

    @Test
    fun `an announcement opens by slug, through the route builder that owns the placeholder`() =
        harness.homeTest {
            val vm = startHome(harness)
            val mark = harness.effects.size

            vm.onEvent(HomeEvent.OnAnnouncementClick("libur-idul-adha"))
            advanceUntilIdle()

            assertEquals(
                listOf(HomeEffect.NavigateTo(Screen.AnnouncementDetail.createRoute("libur-idul-adha"))),
                effectsAfter(mark),
            )
        }

    @Test
    fun `a tile with nowhere to go says so, as information rather than a warning`() = harness.homeTest {
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnFeatureComingSoon)
        advanceUntilIdle()

        assertEquals(
            listOf(HomeEffect.ShowToast("Fitur Segera Hadir", ToastType.INFO)),
            effectsAfter(mark),
        )
    }

    @Test
    fun `the update sheet is opened and closed by the flag the event carries`() = harness.homeTest {
        val vm = startHome(harness)
        assertFalse(vm.uiState.value.isUpdateDetailVisible)

        vm.onEvent(HomeEvent.ToggleUpdateDetail(true))
        assertTrue(vm.uiState.value.isUpdateDetailVisible)

        vm.onEvent(HomeEvent.ToggleUpdateDetail(false))
        assertFalse(vm.uiState.value.isUpdateDetailVisible)
    }

    // ---- sign-out, which must land whatever the network did ----

    @Test
    fun `signing out clears the session and the process-wide school, keeping the picked one`() = harness.homeTest {
        SchoolProvider.setCurrentBaseUrl("https://sekolah.example/")
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnLogoutClick)
        advanceUntilIdle()

        coVerify { harness.signOutUseCase() }
        coVerify { harness.sessionRepository.clearSession() }
        // Kept on disk (SG-4) so the picker opens on the same school after signing out.
        coVerify(exactly = 0) { harness.sessionRepository.clearBaseUrl() }
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(
            listOf(HomeEffect.NavigateToLogin("Berhasil Keluar")),
            effectsAfter(mark),
        )
    }

    /**
     * The device is signed out locally whatever the server said — the alternative is a user stuck
     * on a screen they asked to leave. The only difference is that the toast is dropped: there is
     * nothing honest to congratulate them on.
     */
    @Test
    fun `a sign-out that throws still clears everything, silently`() = harness.homeTest {
        SchoolProvider.setCurrentBaseUrl("https://sekolah.example/")
        coEvery { harness.signOutUseCase() } throws IllegalStateException("no network")
        val vm = startHome(harness)
        val mark = harness.effects.size

        vm.onEvent(HomeEvent.OnLogoutClick)
        advanceUntilIdle()

        coVerify { harness.sessionRepository.clearSession() }
        coVerify(exactly = 0) { harness.sessionRepository.clearBaseUrl() }
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(listOf(HomeEffect.NavigateToLogin()), effectsAfter(mark))
        assertNull((effectsAfter(mark).single() as HomeEffect.NavigateToLogin).message)
    }
}
