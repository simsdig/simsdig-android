package com.android.feature.achievement.ui.list

import android.util.Log
import com.android.core.common.Resource
import com.android.feature.achievement.FakeAchievementRepository
import com.android.feature.achievement.achievement
import com.android.feature.achievement.domain.usecase.GetMyAchievementsUseCase
import com.android.feature.achievement.recordEffects
import com.android.feature.achievement.ui.components.FILTER_ALL
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CompletableDeferred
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

/**
 * The Prestasi list: one read on open, one in-memory filter, one pull to refresh.
 *
 * The filter is the part worth pinning. It matches the chip's **label** — the Indonesian word on
 * screen — against the decoded type's label, not an api key against an api key, so it is only ever
 * one rename away from matching nothing at all. And because an unrecognised type decodes to
 * `LAINNYA` (see `AchievementUiMapperTest`), a prestasi whose type the server renamed collects under
 * the "Lainnya" chip alongside the genuine ones, with nothing to tell them apart.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AchievementListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAchievementRepository()

    /**
     * The error path logs what it saw, and `android.util.Log` is a throwing stub on the JVM test
     * classpath — so a refusal would fail at the diagnostic rather than at the assertion.
     */
    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.e(any(), any<String>()) } returns 0
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkStatic(Log::class)
    }

    private fun viewModel() = AchievementListViewModel(GetMyAchievementsUseCase(repository))

    private fun stored() = listOf(
        achievement(id = "ach-1", name = "Juara 1 OSN", type = "SAINS"),
        achievement(id = "ach-2", name = "Juara 2 FLS2N", type = "SENI"),
        achievement(id = "ach-3", name = "Juara 3 O2SN", type = "OLAHRAGA")
    )

    // ---- the load on open ----

    @Test
    fun `the list is read once when the screen opens`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()

        advanceUntilIdle()

        // Not a refresh: the first read may legitimately be answered from the two-minute cache.
        assertEquals(listOf(false), repository.listCalls)
        assertEquals(listOf("ach-1", "ach-2", "ach-3"), vm.uiState.value.achievements.map { it.id })
        assertEquals(3, vm.uiState.value.filteredAchievements.size)
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `the spinner is up while that read is in flight`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.listGate = gate
        val vm = viewModel()

        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)
        assertFalse("a first load is not a refresh", vm.uiState.value.isRefreshing)

        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `an account with no prestasi is an empty screen, not an error`() = runTest {
        val vm = viewModel()

        advanceUntilIdle()

        assertEquals(emptyList<Any>(), vm.uiState.value.achievements)
        assertEquals(emptyList<Any>(), vm.uiState.value.filteredAchievements)
        assertNull(vm.uiState.value.error)
    }

    // ---- the chips ----

    @Test
    fun `the screen opens on Semua, showing everything`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()

        advanceUntilIdle()

        assertEquals(FILTER_ALL, vm.uiState.value.selectedFilter)
        assertEquals(3, vm.uiState.value.filteredAchievements.size)
    }

    @Test
    fun `a chip narrows the list to the type it names`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("Sains")

        assertEquals(listOf("ach-1"), vm.uiState.value.filteredAchievements.map { it.id })
        // The whole list is kept beside the filtered one, so switching chips costs no read.
        assertEquals(3, vm.uiState.value.achievements.size)
    }

    /**
     * The chip carries the label, not the api key. Worth stating outright: every other comparison in
     * this feature is made against an `apiKey`, and this one would silently match nothing if it were
     * changed to follow suit.
     */
    @Test
    fun `the api key is not what the chip matches on`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("SAINS")

        assertEquals(emptyList<Any>(), vm.uiState.value.filteredAchievements)
    }

    @Test
    fun `Semua puts everything back`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("Seni")
        assertEquals(1, vm.uiState.value.filteredAchievements.size)

        vm.selectFilter(FILTER_ALL)

        assertEquals(3, vm.uiState.value.filteredAchievements.size)
    }

    /**
     * The filter is re-applied when the rows land, not only when the chip is tapped — otherwise a
     * chip chosen while the read was still in flight would be shown as selected over an unfiltered
     * list.
     */
    @Test
    fun `a chip chosen before the rows arrive still applies to them`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()

        // Deliberately before the first advance: the read has not run yet.
        vm.selectFilter("Olahraga")
        advanceUntilIdle()

        assertEquals("Olahraga", vm.uiState.value.selectedFilter)
        assertEquals(listOf("ach-3"), vm.uiState.value.filteredAchievements.map { it.id })
    }

    /**
     * The cost of the `LAINNYA` fallback, seen from the list: a type this build cannot name is
     * filed under the same chip as a prestasi genuinely recorded as "Lainnya".
     */
    @Test
    fun `a type this build cannot name collects under Lainnya with the genuine ones`() = runTest {
        repository.listResult = Resource.Success(
            listOf(
                achievement(id = "ach-1", type = "LAINNYA"),
                achievement(id = "ach-2", type = "ROBOTIK"),
                achievement(id = "ach-3", type = "SAINS")
            )
        )
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("Lainnya")

        assertEquals(listOf("ach-1", "ach-2"), vm.uiState.value.filteredAchievements.map { it.id })
    }

    // ---- pull to refresh ----

    @Test
    fun `a pull to refresh asks the server rather than the cache`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.listCalls)
    }

    /**
     * A refresh happens over rows that are already on screen, so it raises the pull-to-refresh
     * indicator and not the full-screen spinner — which would blank out the list being refreshed.
     */
    @Test
    fun `a refresh raises the refresh indicator, never the loading one`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()
        advanceUntilIdle()

        val gate = CompletableDeferred<Unit>()
        repository.listGate = gate
        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isRefreshing)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("the rows stay on screen throughout", 3, vm.uiState.value.filteredAchievements.size)

        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isRefreshing)
    }

    // ---- navigation ----

    @Test
    fun `tapping a card opens that achievement`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.openAchievement("ach-1")
        advanceUntilIdle()

        assertEquals(listOf(AchievementListEffect.NavigateToDetail("ach-1")), effects)
    }

    /** A row the server sent without an id maps to `""`; there is nothing to open. */
    @Test
    fun `a card with no id opens nothing at all`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.openAchievement("")
        advanceUntilIdle()

        assertEquals(emptyList<AchievementListEffect>(), effects)
    }

    @Test
    fun `the create and back actions leave the screen`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.navigateToCreate()
        advanceUntilIdle()
        vm.navigateBack()
        advanceUntilIdle()

        assertEquals(
            listOf(AchievementListEffect.NavigateToCreate, AchievementListEffect.NavigateBack),
            effects
        )
    }

    // ---- refusals ----

    @Test
    fun `a failed read is announced and recorded`() = runTest {
        repository.listResult = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        // Attached before the read the constructor started has had a chance to run.
        val effects = recordEffects(vm.effect)

        advanceUntilIdle()

        assertEquals(listOf(AchievementListEffect.ShowToast("Masalah koneksi internet")), effects)
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a successful read clears an error left over from the last one`() = runTest {
        repository.listResult = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)

        repository.listResult = Resource.Success(stored())
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(3, vm.uiState.value.filteredAchievements.size)
    }
}
