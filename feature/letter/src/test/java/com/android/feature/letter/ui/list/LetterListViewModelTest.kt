package com.android.feature.letter.ui.list

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.FakeOutgoingLetterRepository
import com.android.feature.letter.domain.usecase.outgoing.GetSharedDocumentsUseCase
import com.android.feature.letter.domain.usecase.GetLetterApprovalsUseCase
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingRolesUseCase
import com.android.feature.letter.domain.model.request.Appointment
import com.android.feature.letter.domain.model.request.ApprovalStatus
import com.android.feature.letter.letter
import com.android.feature.letter.record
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
import org.junit.Assert.assertNull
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
    private val outgoing = FakeOutgoingLetterRepository()
    /**
     * The screen re-reads `GET api/users/me` and `GET api/users/me/session` to pick up a permission
     * change, not `/api/auth/get-session`, which answers 401 to an OAuth access token since SG-4.
     */
    private val users: UserRepository = mockk(relaxed = true) {
        coEvery { getCurrentUser(any()) } returns Resource.Success(currentUser())
        coEvery { getSessionAccess() } returns Resource.Success(sessionAccess())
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
        syncSessionUseCase = SyncSessionUseCase(users, session),
        getSharedDocumentsUseCase = GetSharedDocumentsUseCase(outgoing),
        getLetterApprovalsUseCase = GetLetterApprovalsUseCase(repository),
        getOutgoingRolesUseCase = GetOutgoingRolesUseCase(outgoing),
        schoolTimeZone = SchoolTimeZone(school = { null }),
    )

    private fun currentUser() = CurrentUser(
        user = UserInfo(
            id = "user-1",
            name = "Fauzan",
            nickname = null,
            email = "fauzan@sekolah.id",
            image = null,
            emailVerified = true,
            active = true,
            secondaryEmail = null,
            createdAt = null,
            updatedAt = null,
        ),
        profile = UserProfile.General,
        type = UserType.STUDENT,
    )

    private fun sessionAccess(permissions: List<String> = listOf("submit:letter")) = SessionAccess(
        roles = listOf("Siswa"),
        permissions = permissions,
        isHomeroomTeacher = false,
    )

    private fun grant(vararg permissions: String) {
        ability.value = Ability.from(permissions.toList())
    }

    /** One of each status, with titles and reasons a search can tell apart. */
    private fun aMixedInbox() {
        repository.lettersAnswer = {
            Resource.Success(
                listOf(
                    letter(id = "l-1", subject = "Izin Lomba", reason = "OSN provinsi", status = "PENDING", approvalStatus = ApprovalStatus.PENDING),
                    letter(id = "l-2", subject = "Surat Tugas", reason = "Pelatihan guru", status = "PROCESS"),
                    letter(id = "l-3", subject = "Keterangan Aktif", reason = "Beasiswa", status = "APPROVED"),
                    letter(id = "l-4", subject = "Rekomendasi", reason = "Pendaftaran kampus", status = "REJECTED"),
                    letter(id = "l-5", subject = "Dispensasi", reason = "Lomba futsal", status = "REVISION"),
                    letter(id = "l-6", subject = "Izin Keluar", reason = "Kontrol dokter", status = "CANCELLED"),
                    letter(
                        id = "l-7", subject = "Legalisir", reason = "Melamar kerja", status = "PROCESS",
                        appointment = Appointment("2026-11-20", "08:00", "11:00", "Ijazah asli"),
                    ),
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

        assertEquals(7, vm.uiState.value.letters.size)
        assertEquals(7, vm.uiState.value.filteredLetters.size)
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
    fun `letters that could not be read are a failed page, and Coba Lagi loads them`() = runTest {
        repository.lettersAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)

        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        repository.lettersGate = gate
        aMixedInbox()
        vm.refresh()
        advanceUntilIdle()
        assertEquals("the failure stays until the answer is there", "Masalah koneksi internet", vm.uiState.value.loadError)

        gate.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.uiState.value.loadError)
        assertEquals(7, vm.uiState.value.filteredLetters.size)
    }

    @Test
    fun `an account without letters is an empty page, until a refresh fails`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.filteredLetters.isEmpty())
        assertNull(vm.uiState.value.loadError)

        repository.lettersAnswer = { Resource.Error("Masalah koneksi internet") }
        vm.refresh()
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.loadError)
    }

    @Test
    fun `a refused session is a failed page too, and is not asked again by itself`() = runTest {
        repository.lettersAnswer = { Resource.Error("Sesi berakhir", isUnauthorized = true) }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals("Sesi berakhir", vm.uiState.value.loadError)
        assertEquals(1, repository.userLetterCalls.size)
    }

    @Test
    fun `letters on screen stay when a refresh fails, and a filter without a match is no failure`() = runTest {
        repository.lettersAnswer = { Resource.Success(listOf(letter(id = "l-1", subject = "Izin Lomba", status = "PROCESS"))) }
        val vm = viewModel()
        advanceUntilIdle()

        repository.lettersAnswer = { Resource.Error("Masalah koneksi internet") }
        vm.refresh()
        advanceUntilIdle()
        assertEquals(listOf("l-1"), vm.uiState.value.filteredLetters.map { it.id })
        assertNull(vm.uiState.value.loadError)

        vm.selectFilter(LetterListFilter.DONE.label)
        assertTrue(vm.uiState.value.filteredLetters.isEmpty())
        assertNull(vm.uiState.value.loadError)
    }

    @Test
    fun `pull-to-refresh goes past the cache and re-reads the session`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.userLetterCalls)
        coVerify(exactly = 1) { users.getCurrentUser(true) }
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `every refresh flag goes to the network, so a second create reloads the list again`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        repeat(2) {
            repository.lettersAnswer = { Resource.Success(listOf(letter(id = "new-$it"))) }
            vm.refresh()
            advanceUntilIdle()
            assertEquals(listOf("new-$it"), vm.uiState.value.letters.map { row -> row.id })
        }

        assertEquals(listOf(false, true, true), repository.userLetterCalls)
    }

    @Test
    fun `a slow earlier read cannot overwrite the reload that came after it`() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        repository.lettersGate = gate
        repository.lettersAnswer = { Resource.Success(listOf(letter(id = "old"))) }
        val vm = viewModel()
        advanceUntilIdle()

        repository.lettersGate = null
        repository.lettersAnswer = { Resource.Success(listOf(letter(id = "created"))) }
        vm.refresh()
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("created"), vm.uiState.value.letters.map { it.id })
    }

    @Test
    fun `a refreshed session writes its permissions back`() = runTest {
        coEvery { users.getSessionAccess() } returns Resource.Success(
            sessionAccess(permissions = listOf("submit:letter", "manage:letter"))
        )
        val vm = viewModel()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        coVerify(exactly = 1) { session.savePermissions(listOf("submit:letter", "manage:letter")) }
    }

    @Test
    fun `a failed session read leaves the stored permissions alone`() = runTest {
        coEvery { users.getCurrentUser(any()) } returns Resource.Error("Sesi berakhir")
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
            "Menunggu persetujuan" to "l-1",
            "Diproses" to "l-2",
            "Selesai" to "l-3",
            "Ditolak" to "l-4",
            "Dikembalikan" to "l-5",
            "Dibatalkan" to "l-6",
            "Dijadwalkan" to "l-7",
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

        // "Semua" shows all seven; each of the other seven shows exactly one. A label added to
        // `filterOptions` without a branch in `filterLetters` would show all six and look right.
        vm.uiState.value.filterOptions.forEach { label ->
            vm.selectFilter(label)
            advanceUntilIdle()
            val shown = vm.uiState.value.filteredLetters.size
            assertEquals(label, if (label == "Semua") 7 else 1, shown)
        }
    }

    @Test
    fun `an unrecognised filter shows everything rather than nothing`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("Kadaluarsa")
        advanceUntilIdle()

        assertEquals(7, vm.uiState.value.filteredLetters.size)
    }

    @Test
    fun `choosing a filter also closes the menu`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.toggleFilterMenu(true)
        assertTrue(vm.uiState.value.isFilterMenuExpanded)

        vm.selectFilter("Dikembalikan")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isFilterMenuExpanded)
        assertEquals("Dikembalikan", vm.uiState.value.selectedFilter)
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
        assertEquals(7, vm.uiState.value.filteredLetters.size)
    }

    @Test
    fun `the search and the filter both have to agree`() = runTest {
        aMixedInbox()
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectFilter("Menunggu persetujuan")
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
