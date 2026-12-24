package com.android.feature.achievement.ui.list

import android.util.Log
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import com.android.feature.achievement.domain.usecase.GetAchievementsUseCase
import com.android.feature.achievement.ui.components.AchievementStatusFilter
import kotlinx.coroutines.flow.MutableStateFlow
import io.mockk.mockk
import com.android.feature.achievement.FakeAchievementRepository
import com.android.feature.achievement.achievement
import com.android.feature.achievement.domain.usecase.GetMyAchievementsUseCase
import com.android.feature.achievement.recordEffects
import com.android.feature.achievement.ui.components.FILTER_ALL
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CancellationException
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

    private val ability = MutableStateFlow(Ability.EMPTY)

    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns ability
    }

    private fun grantVerifier() {
        ability.value = Ability.from(listOf("verify:achievement"))
    }

    private fun viewModel() = AchievementListViewModel(
        getMyAchievementsUseCase = GetMyAchievementsUseCase(repository),
        getAchievementsUseCase = GetAchievementsUseCase(repository),
        sessionRepository = session
    )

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
    fun `the state is loading before the ability flow has emitted`() = runTest {
        val vm = viewModel()

        assertTrue(vm.uiState.value.isLoading)
        assertEquals(emptyList<Any>(), vm.uiState.value.achievements)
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

    @Test
    fun `prestasi that could not be read are a failed page, and Coba Lagi loads them`() = runTest {
        repository.listResult = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)

        val gate = CompletableDeferred<Unit>()
        repository.listGate = gate
        repository.listResult = Resource.Success(stored())
        vm.refresh()
        advanceUntilIdle()
        assertEquals("the failure stays until the answer is there", "Masalah koneksi internet", vm.uiState.value.loadError)

        gate.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.uiState.value.loadError)
        assertEquals(3, vm.uiState.value.filteredAchievements.size)
    }

    @Test
    fun `a verifier's school-wide list that could not be read is a failed page too`() = runTest {
        grantVerifier()
        repository.allResult = Resource.Error("Masalah koneksi internet")
        val vm = viewModel()

        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)
    }

    @Test
    fun `an account with no prestasi is no failed page, until a refresh fails`() = runTest {
        val vm = viewModel()

        advanceUntilIdle()

        assertTrue(vm.uiState.value.filteredAchievements.isEmpty())
        assertNull(vm.uiState.value.loadError)

        repository.listResult = Resource.Error("Masalah koneksi internet")
        vm.refresh()
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)
    }

    /** The real repository answers a cancelled read with an error of its own, which must not become the page. */
    @Test
    fun `a status chosen while the first list loads does not leave the cancelled read's error`() = runTest {
        grantVerifier()
        val never = CompletableDeferred<Unit>()
        val catching = object : AchievementRepository by repository {
            override suspend fun getAchievements(status: String?): Resource<List<Achievement>> {
                if (status != null) return Resource.Success(emptyList())
                return try {
                    never.await()
                    Resource.Success(emptyList())
                } catch (e: CancellationException) {
                    Resource.Error("Job was cancelled")
                }
            }
        }
        val vm = AchievementListViewModel(
            getMyAchievementsUseCase = GetMyAchievementsUseCase(catching),
            getAchievementsUseCase = GetAchievementsUseCase(catching),
            sessionRepository = session
        )
        advanceUntilIdle()

        vm.selectStatus(AchievementStatusFilter.PENDING)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.error)
        assertNull(vm.uiState.value.loadError)
    }

    @Test
    fun `rows stay when a refresh fails, and a chip without a match is no failure`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()
        advanceUntilIdle()

        repository.listResult = Resource.Error("Masalah koneksi internet")
        vm.refresh()
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.filteredAchievements.size)
        assertNull(vm.uiState.value.loadError)

        vm.selectFilter("Lainnya")
        assertTrue(vm.uiState.value.filteredAchievements.isEmpty())
        assertNull(vm.uiState.value.loadError)
    }

    // ---- the verifier's view ----

    @Test
    fun `a verifier reads the school-wide list and never the personal one`() = runTest {
        grantVerifier()
        repository.allResult = Resource.Success(stored())
        val vm = viewModel()

        advanceUntilIdle()

        assertEquals(listOf<String?>(null), repository.allCalls)
        assertEquals(emptyList<Boolean>(), repository.listCalls)
        assertTrue(vm.uiState.value.isVerifier)
        assertEquals(3, vm.uiState.value.filteredAchievements.size)
    }

    @Test
    fun `nothing is read until the grant is known, and then only once`() = runTest {
        val vm = viewModel()

        advanceUntilIdle()

        assertEquals(1, repository.listCalls.size + repository.allCalls.size)
        assertFalse(vm.uiState.value.isVerifier)
    }

    @Test
    fun `someone without the grant keeps the personal list and has no status row`() = runTest {
        repository.listResult = Resource.Success(stored())
        val vm = viewModel()

        advanceUntilIdle()
        vm.selectStatus(AchievementStatusFilter.PENDING)
        advanceUntilIdle()

        assertEquals(listOf(false), repository.listCalls)
        assertEquals(emptyList<String?>(), repository.allCalls)
        assertFalse(vm.uiState.value.isVerifier)
        assertEquals(AchievementStatusFilter.ALL, vm.uiState.value.selectedStatus)
    }

    @Test
    fun `a status chip asks the server for that status`() = runTest {
        grantVerifier()
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectStatus(AchievementStatusFilter.PENDING)
        advanceUntilIdle()
        vm.selectStatus(AchievementStatusFilter.ALL)
        advanceUntilIdle()

        assertEquals(listOf(null, "PENDING", null), repository.allCalls)
        assertEquals(AchievementStatusFilter.ALL, vm.uiState.value.selectedStatus)
    }

    @Test
    fun `choosing the status already chosen reads nothing`() = runTest {
        grantVerifier()
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectStatus(AchievementStatusFilter.ALL)
        advanceUntilIdle()

        assertEquals(1, repository.allCalls.size)
    }

    @Test
    fun `the category chip stays when the status changes and narrows the new rows`() = runTest {
        grantVerifier()
        repository.allByStatus["PENDING"] = Resource.Success(
            listOf(
                achievement(id = "p-1", type = "SAINS"),
                achievement(id = "p-2", type = "SENI")
            )
        )
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("Sains")
        vm.selectStatus(AchievementStatusFilter.PENDING)
        advanceUntilIdle()

        assertEquals("Sains", vm.uiState.value.selectedFilter)
        assertEquals(listOf("p-1"), vm.uiState.value.filteredAchievements.map { it.id })
    }

    @Test
    fun `a status change shows the loading state while the new rows are read`() = runTest {
        grantVerifier()
        val vm = viewModel()
        advanceUntilIdle()
        repository.allGates["APPROVED"] = CompletableDeferred()

        vm.selectStatus(AchievementStatusFilter.APPROVED)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)
        repository.allGates.getValue("APPROVED").complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `a slow answer for an old status cannot overwrite the newer one`() = runTest {
        grantVerifier()
        repository.allByStatus["PENDING"] = Resource.Success(listOf(achievement(id = "old")))
        repository.allByStatus["REJECTED"] = Resource.Success(listOf(achievement(id = "new")))
        val slow = CompletableDeferred<Unit>()
        repository.allGates["PENDING"] = slow
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectStatus(AchievementStatusFilter.PENDING)
        advanceUntilIdle()
        vm.selectStatus(AchievementStatusFilter.REJECTED)
        advanceUntilIdle()
        slow.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("new"), vm.uiState.value.achievements.map { it.id })
    }

    @Test
    fun `a refresh keeps the chosen status`() = runTest {
        grantVerifier()
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectStatus(AchievementStatusFilter.PENDING)
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(null, "PENDING", "PENDING"), repository.allCalls)
    }

    @Test
    fun `gaining the grant later reloads from the school-wide route`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        grantVerifier()
        advanceUntilIdle()

        assertEquals(listOf(false), repository.listCalls)
        assertEquals(listOf<String?>(null), repository.allCalls)
        assertTrue(vm.uiState.value.isVerifier)
    }

    @Test
    fun `losing the grant falls back to the personal list and clears the status`() = runTest {
        grantVerifier()
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectStatus(AchievementStatusFilter.PENDING)
        advanceUntilIdle()

        ability.value = Ability.EMPTY
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isVerifier)
        assertEquals(AchievementStatusFilter.ALL, vm.uiState.value.selectedStatus)
        assertEquals(listOf(false), repository.listCalls)
    }
}
