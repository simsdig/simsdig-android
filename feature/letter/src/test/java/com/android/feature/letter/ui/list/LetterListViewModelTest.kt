package com.android.feature.letter.ui.list

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.AuthRepository
import com.android.core.common.session.GetSessionUseCase
import com.android.core.common.session.SessionRepository
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.letter
import com.android.feature.letter.record
import com.android.feature.letter.sessionResp
import com.android.feature.letter.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The list screen: which letters survive the filter and the search box, and what a pull-to-refresh
 * actually re-fetches.
 *
 * Two things here are easy to get wrong from the outside. The status filter matches on the
 * *Indonesian label* rather than on the enum, and anything it does not recognise falls through to
 * `else -> true` — showing everything, not nothing. And `refresh()` does two independent jobs:
 * it re-reads the letters past the 2-minute cache and, separately, re-reads the session so a
 * permission change lands without a sign-out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()
    private val authRepository: AuthRepository = mockk(relaxed = true) {
        coEvery { getSession() } returns Resource.Success(sessionResp())
    }

    private val ability = MutableStateFlow(Ability.EMPTY)
    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns ability
    }

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LetterListViewModel(
        getUserLettersUseCase = GetUserLettersUseCase(repository),
        sessionRepository = session,
        getSessionUseCase = GetSessionUseCase(authRepository),
    )

    private fun grant(vararg permissions: String) {
        ability.value = Ability.from(permissions.toList())
    }

    /** One of each status, with titles and reasons a search can tell apart. */
    private fun aMixedInbox() {
        repository.lettersAnswer = {
            Resource.Success(
                listOf(
                    letter(id = "l-1", subject = "Izin Lomba", reason = "OSN provinsi", status = "PENDING"),
                    letter(id = "l-2", subject = "Surat Tugas", reason = "Pelatihan guru", status = "PROCESS"),
                    letter(id = "l-3", subject = "Keterangan Aktif", reason = "Beasiswa", status = "APPROVED"),
                    letter(id = "l-4", subject = "Rekomendasi", reason = "Pendaftaran kampus", status = "REJECTED"),
                    letter(id = "l-5", subject = "Dispensasi", reason = "Lomba futsal", status = "REVISION"),
                    letter(id = "l-6", subject = "Izin Keluar", reason = "Kontrol dokter", status = "CANCELLED"),
                )
            )
        }
    }

    // ---- loading ----

    @Test
    fun `the first read is allowed to come off the cache`() = runTest {
        viewModel()
        advanceUntilIdle()

        assertEquals(listOf(false), repository.userLetterCalls)
    }

    @Test
    fun `a loaded list is shown unfiltered`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(6, vm.uiState.value.letters.size)
        assertEquals(6, vm.uiState.value.filteredLetters.size)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `a failed read is reported once, as a toast and as state`() = runTest {
        repository.lettersAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertEquals(listOf(LetterListEffect.ShowToast("Masalah koneksi internet")), effects)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `pull-to-refresh goes past the cache and re-reads the session`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.userLetterCalls)
        coVerify(exactly = 1) { authRepository.getSession() }
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a refreshed session writes its permissions back`() = runTest {
        coEvery { authRepository.getSession() } returns Resource.Success(
            sessionResp(permissions = listOf("submit:letter", null, "manage:letter"))
        )
        val vm = viewModel()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        // The nulls the DTO allows are dropped before anything is stored.
        coVerify(exactly = 1) { session.savePermissions(listOf("submit:letter", "manage:letter")) }
    }

    @Test
    fun `a failed session read leaves the stored permissions alone`() = runTest {
        coEvery { authRepository.getSession() } returns Resource.Error("Sesi berakhir")
        val vm = viewModel()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        // Better a stale permission set than an empty one: wiping it would hide the create button
        // from someone who is merely offline.
        coVerify(exactly = 0) { session.savePermissions(any()) }
    }

    // ---- the status filter ----

    @Test
    fun `each Indonesian filter label selects its own status`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        val expected = mapOf(
            "Menunggu" to "l-1",
            "Diproses" to "l-2",
            "Disetujui" to "l-3",
            "Ditolak" to "l-4",
            "Revisi" to "l-5",
            "Dibatalkan" to "l-6",
        )

        expected.forEach { (label, id) ->
            vm.selectFilter(label)
            advanceUntilIdle()
            assertEquals(label, listOf(id), vm.uiState.value.filteredLetters.map { it.id })
        }
    }

    @Test
    fun `every label the menu offers is one filterLetters knows`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        // "Semua" shows all six; each of the other six shows exactly one. A label added to
        // `filterOptions` without a branch in `filterLetters` would show all six and look right.
        vm.uiState.value.filterOptions.forEach { label ->
            vm.selectFilter(label)
            advanceUntilIdle()
            val shown = vm.uiState.value.filteredLetters.size
            assertEquals(label, if (label == "Semua") 6 else 1, shown)
        }
    }

    @Test
    fun `an unrecognised filter shows everything rather than nothing`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("Kadaluarsa")
        advanceUntilIdle()

        assertEquals(6, vm.uiState.value.filteredLetters.size)
    }

    @Test
    fun `choosing a filter also closes the menu`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.toggleFilterMenu(true)
        assertTrue(vm.uiState.value.isFilterMenuExpanded)

        vm.selectFilter("Revisi")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isFilterMenuExpanded)
        assertEquals("Revisi", vm.uiState.value.selectedFilter)
    }

    // ---- the search box ----

    @Test
    fun `search matches the title, case-insensitively`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.updateSearchQuery("izin")
        advanceUntilIdle()

        assertEquals(listOf("l-1", "l-6"), vm.uiState.value.filteredLetters.map { it.id })
    }

    @Test
    fun `search matches the description too`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.updateSearchQuery("lomba")
        advanceUntilIdle()

        // l-1 matches on its title, l-5 only on its reason — one search box, two fields.
        assertEquals(listOf("l-1", "l-5"), vm.uiState.value.filteredLetters.map { it.id })
    }

    @Test
    fun `an empty query matches everything`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.updateSearchQuery("dispensasi")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredLetters.size)

        vm.updateSearchQuery("")
        advanceUntilIdle()
        assertEquals(6, vm.uiState.value.filteredLetters.size)
    }

    @Test
    fun `the search and the filter both have to agree`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("Menunggu")
        vm.updateSearchQuery("izin")
        advanceUntilIdle()

        assertEquals(listOf("l-1"), vm.uiState.value.filteredLetters.map { it.id })

        vm.updateSearchQuery("tugas")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.filteredLetters.isEmpty())
    }

    // ---- the create button ----

    @Test
    fun `the create button follows submit letter`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canCreateLetter)

        grant("submit:letter")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canCreateLetter)
    }

    @Test
    fun `a reviewer's manage letter also satisfies it`() = runTest {
        val vm = viewModel()
        grant("manage:letter")
        advanceUntilIdle()

        // `manage` is a CASL wildcard action, so a holder of `manage:letter` may also raise one.
        assertTrue(vm.uiState.value.canCreateLetter)
    }

    // ---- navigation ----

    @Test
    fun `opening a letter carries its id`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.navigateToDetail("letter-1")
        vm.navigateToCreate()
        advanceUntilIdle()

        assertEquals(
            listOf(LetterListEffect.NavigateToDetail("letter-1"), LetterListEffect.NavigateToCreate),
            effects
        )
    }
}
