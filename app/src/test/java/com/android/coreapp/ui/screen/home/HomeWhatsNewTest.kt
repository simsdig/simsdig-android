package com.android.coreapp.ui.screen.home

import com.android.core.common.Resource
import com.android.coreapp.BuildConfig
import com.android.coreapp.HomeViewModelHarness
import com.android.coreapp.homeTest
import com.android.coreapp.resetProcessWideState
import com.android.coreapp.silenceAndroidLog
import com.android.coreapp.startHome
import com.android.coreapp.ui.screen.home.whatsnew.WhatsNewContent
import com.android.coreapp.ui.screen.home.whatsnew.WhatsNewRelease
import com.android.coreapp.whatsNewRelease
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Test

/**
 * The what's-new gate: four outcomes, of which exactly one shows a modal. The other three either
 * move the marker or write nothing at all, and swapping any two of them is completely silent.
 *
 * **Why `current()` is stubbed rather than asserted on.** `WhatsNewContent` holds one entry, keyed
 * `171`, and the versionCode rises on every upload to Play — so a test that needs a note to exist
 * for *this* build is green today and red at the next merge. Stubbing the lookup keeps all four
 * outcomes pinned on every build; the last test in the file then walks the same gate over the
 * **real** catalogue, behind `assumeNotNull`, so the wiring is still checked end-to-end on the
 * builds that carry a note.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeWhatsNewTest {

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

    private fun givenSeenVersion(version: Int?) {
        coEvery { harness.authPreferences.getWhatsNewSeenVersion() } returns version
    }

    private fun givenThisBuildAnnounces(release: WhatsNewRelease?) {
        mockkObject(WhatsNewContent)
        every { WhatsNewContent.current() } returns release
    }

    // ---- outcome 1: a fresh install ----

    /**
     * No stored code is the only evidence that they have never run an older build. Release notes
     * for a version somebody never had are noise, so the marker is claimed silently and the *next*
     * update is the one that gets to announce itself.
     */
    @Test
    fun `a fresh install claims the current version and shows nothing`() = harness.homeTest {
        givenSeenVersion(null)
        givenThisBuildAnnounces(whatsNewRelease())

        val vm = startHome(harness)

        coVerify(exactly = 1) {
            harness.authPreferences.saveWhatsNewSeenVersion(BuildConfig.VERSION_CODE)
        }
        assertNull(vm.uiState.value.whatsNew)
        // It returns before the catalogue is even consulted.
        verify(exactly = 0) { WhatsNewContent.current() }
    }

    // ---- outcome 2: already seen ----

    @Test
    fun `a marker already at this build writes nothing at all`() = harness.homeTest {
        givenSeenVersion(BuildConfig.VERSION_CODE)
        givenThisBuildAnnounces(whatsNewRelease())

        val vm = startHome(harness)

        coVerify(exactly = 0) { harness.authPreferences.saveWhatsNewSeenVersion(any()) }
        assertNull(vm.uiState.value.whatsNew)
    }

    /** `>=`, not `==` — a sideloaded downgrade must not replay a note the user has closed. */
    @Test
    fun `a marker ahead of this build writes nothing either`() = harness.homeTest {
        givenSeenVersion(BuildConfig.VERSION_CODE + 5)
        givenThisBuildAnnounces(whatsNewRelease())

        val vm = startHome(harness)

        coVerify(exactly = 0) { harness.authPreferences.saveWhatsNewSeenVersion(any()) }
        assertNull(vm.uiState.value.whatsNew)
    }

    // ---- outcome 3: an update with nothing to announce ----

    /**
     * The marker moves anyway. Leaving it where it was would make a later release replay every
     * note between here and there.
     */
    @Test
    fun `an update this build has no note for still moves the marker`() = harness.homeTest {
        givenSeenVersion(BuildConfig.VERSION_CODE - 1)
        givenThisBuildAnnounces(null)

        val vm = startHome(harness)

        coVerify(exactly = 1) {
            harness.authPreferences.saveWhatsNewSeenVersion(BuildConfig.VERSION_CODE)
        }
        assertNull(vm.uiState.value.whatsNew)
    }

    // ---- outcome 4: the one that shows a modal ----

    /**
     * A user who skipped a release entirely is greeted by *this* build's note, not by the one they
     * skipped — the stored code is compared with the current one, not with its successor.
     */
    @Test
    fun `an older marker plus a note for this build raises the modal`() = harness.homeTest {
        val release = whatsNewRelease(versionCode = 9_999, versionName = "9.9.9")
        givenSeenVersion(BuildConfig.VERSION_CODE - 4)
        givenThisBuildAnnounces(release)

        val vm = startHome(harness)

        assertEquals(release, vm.uiState.value.whatsNew)
        // Nothing is written on display: an app killed while the modal was opening still owes it.
        coVerify(exactly = 0) { harness.authPreferences.saveWhatsNewSeenVersion(any()) }
    }

    // ---- the marker, written on dismissal ----

    /**
     * `release.versionCode`, not `BuildConfig.VERSION_CODE`. The two coincide only because
     * `current()` is an exact-key lookup, so the fixture here deliberately carries a code that is
     * nothing like this build's — swapping the two would be invisible otherwise.
     */
    @Test
    fun `dismissing closes the modal and stores the note's own version code`() = harness.homeTest {
        val release = whatsNewRelease(versionCode = 9_999)
        givenSeenVersion(BuildConfig.VERSION_CODE - 1)
        givenThisBuildAnnounces(release)
        val vm = startHome(harness)
        assertEquals(release, vm.uiState.value.whatsNew)

        vm.onEvent(HomeEvent.DismissWhatsNew)
        advanceUntilIdle()

        assertNull(vm.uiState.value.whatsNew)
        coVerify(exactly = 1) { harness.authPreferences.saveWhatsNewSeenVersion(9_999) }
        coVerify(exactly = 0) {
            harness.authPreferences.saveWhatsNewSeenVersion(BuildConfig.VERSION_CODE)
        }
    }

    @Test
    fun `dismissing a modal that was never raised writes nothing`() = harness.homeTest {
        givenSeenVersion(BuildConfig.VERSION_CODE)
        givenThisBuildAnnounces(whatsNewRelease())
        val vm = startHome(harness)
        assertNull(vm.uiState.value.whatsNew)

        vm.onEvent(HomeEvent.DismissWhatsNew)
        advanceUntilIdle()

        coVerify(exactly = 0) { harness.authPreferences.saveWhatsNewSeenVersion(any()) }
    }

    // ---- where the gate is allowed to run from ----

    /**
     * Reaching Beranda is not the same as being signed in: a dead session composes this screen for
     * as long as it takes to be bounced to login, and marking the release seen there would spend
     * the note on somebody who never saw it.
     */
    @Test
    fun `an expired session never reaches the gate`() = harness.homeTest {
        harness.sessionAnswer = { Resource.Error("Unauthorized") }
        coEvery { harness.sessionRepository.getToken() } returns null
        givenSeenVersion(null)
        givenThisBuildAnnounces(whatsNewRelease())

        val vm = startHome(harness)

        coVerify(exactly = 0) { harness.authPreferences.getWhatsNewSeenVersion() }
        coVerify(exactly = 0) { harness.authPreferences.saveWhatsNewSeenVersion(any()) }
        assertNull(vm.uiState.value.whatsNew)
    }

    /** …but a refresh that merely *failed*, with a token still stored, does reach it. */
    @Test
    fun `a failed refresh over a stored token still spends the note`() = harness.homeTest {
        harness.sessionAnswer = { Resource.Error("Unauthorized") }
        givenSeenVersion(BuildConfig.VERSION_CODE - 1)
        givenThisBuildAnnounces(null)

        startHome(harness)

        coVerify(exactly = 1) {
            harness.authPreferences.saveWhatsNewSeenVersion(BuildConfig.VERSION_CODE)
        }
    }

    // ---- the same gate over the real catalogue ----

    /**
     * Not stubbed: this walks the shipped `WhatsNewContent`, so the wiring from `BuildConfig` to
     * the modal is checked for real. It is skipped — rather than failing — on the builds whose
     * version code has no entry, which is most of them.
     */
    @Test
    fun `the shipped catalogue raises its own note when this build has one`() = harness.homeTest {
        val release = WhatsNewContent.current()
        assumeNotNull(release)
        givenSeenVersion(BuildConfig.VERSION_CODE - 1)

        val vm = startHome(harness)

        assertEquals(release, vm.uiState.value.whatsNew)

        vm.onEvent(HomeEvent.DismissWhatsNew)
        advanceUntilIdle()

        assertNull(vm.uiState.value.whatsNew)
        coVerify(exactly = 1) {
            harness.authPreferences.saveWhatsNewSeenVersion(release!!.versionCode)
        }
    }
}
