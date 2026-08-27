package com.android.feature.extracurricular.ui.list

import androidx.lifecycle.ViewModel
import com.android.core.common.Resource
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.extracurricular.CLUB_ID
import com.android.feature.extracurricular.CLUB_SLUG
import com.android.feature.extracurricular.FakeExtracurricularRepository
import com.android.feature.extracurricular.FakeUserRepository
import com.android.feature.extracurricular.InMemoryPreferences
import com.android.feature.extracurricular.USER_ID
import com.android.feature.extracurricular.clubTest
import com.android.feature.extracurricular.data.local.ExtracurricularJoinPreferences
import com.android.feature.extracurricular.listItem
import com.android.feature.extracurricular.membership
import com.android.feature.extracurricular.record
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.usecase.GetExtracurricularsUseCase
import com.android.feature.extracurricular.domain.usecase.GetMyMembershipsUseCase
import com.android.feature.extracurricular.ui.JoinState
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
 * The card list, whose whole job is to merge three sources into one badge per card: the clubs
 * themselves, the join outcomes recorded on this device, and the memberships the server reports.
 *
 * The `init` fan-out is what makes that possible and what makes it worth pinning — three independent
 * reads start at once, none of them waits for the others, and each one has to be able to land last.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExtracurricularListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExtracurricularRepository()
    private val users = FakeUserRepository()
    private val preferences = ExtracurricularJoinPreferences(InMemoryPreferences())
    private val built = mutableListOf<ViewModel>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ExtracurricularListViewModel(
        getExtracurriculars = GetExtracurricularsUseCase(repository),
        getMyMemberships = GetMyMembershipsUseCase(repository),
        joinPreferences = preferences,
        getCurrentUser = GetCurrentUserUseCase(users),
    ).also { built += it }

    // ---------- the init fan-out ----------

    @Test
    fun `opening the screen reads the clubs and the memberships, neither of them forced`() =
        clubTest(built) {
            val vm = viewModel()
            advanceUntilIdle()

            assertEquals(listOf(false), repository.listCalls)
            assertEquals(listOf(false), repository.membershipsCalls)
            assertEquals(listOf(CLUB_ID), vm.uiState.value.all.map { it.id })
            assertFalse(vm.uiState.value.isLoading)
            assertNull(vm.uiState.value.error)
        }

    @Test
    fun `the spinner is only for the first read of an empty screen`() = clubTest(built) {
        val vm = viewModel()

        assertFalse("nothing has run yet", vm.uiState.value.isLoading)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    /**
     * The recorded outcomes are collected rather than read once: this screen stays on the back stack
     * while the detail is open, so applying there has to reach the card when the user pops back.
     */
    @Test
    fun `a join recorded elsewhere reaches the card without a reload`() = clubTest(built) {
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(JoinState.Idle, vm.uiState.value.joinStateOf(CLUB_ID))

        preferences.setStatus(USER_ID, CLUB_ID, MemberStatus.PENDING)
        advanceUntilIdle()

        assertEquals(JoinState.Pending, vm.uiState.value.joinStates[CLUB_ID])
        assertEquals(listOf(false), repository.listCalls)
    }

    /** The recorded map is scoped per user, so another account's outcomes never show through. */
    @Test
    fun `another account's recorded outcomes are not read`() = clubTest(built) {
        preferences.setStatus("user-2", CLUB_ID, MemberStatus.APPROVED)

        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.joinStates.isEmpty())
    }

    @Test
    fun `the server's memberships become the map the cards answer from`() = clubTest(built) {
        repository.membershipsAnswer = {
            Resource.Success(listOf(membership(status = MemberStatus.APPROVED)))
        }

        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.serverMembershipsLoaded)
        assertEquals(JoinState.Joined, vm.uiState.value.joinStateOf(CLUB_ID))
    }

    /** A pembina is 403'd by `me`; the local map has to stay in charge rather than being blanked. */
    @Test
    fun `a refused membership read leaves the local record standing`() = clubTest(built) {
        preferences.setStatus(USER_ID, CLUB_ID, MemberStatus.APPROVED)
        repository.membershipsAnswer = { Resource.Error("Bukan siswa") }

        val vm = viewModel()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.serverMembershipsLoaded)
        assertEquals(JoinState.Joined, vm.uiState.value.joinStateOf(CLUB_ID))
    }

    /** No signed-in user means no key to read the recorded outcomes under, so that half is skipped. */
    @Test
    fun `a session with no user reads no local outcomes but still loads the clubs`() = clubTest(built) {
        users.answer = { Resource.Error("Sesi telah berakhir") }

        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.joinStates.isEmpty())
        assertEquals(listOf(CLUB_ID), vm.uiState.value.all.map { it.id })
    }

    // ---------- refresh ----------

    @Test
    fun `pull to refresh forces both reads`() = clubTest(built) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.listCalls)
        assertEquals(listOf(false, true), repository.membershipsCalls)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a refresh raises the refreshing flag and not the loading one`() = clubTest(built) {
        val vm = viewModel()
        advanceUntilIdle()
        repository.listAnswer = { Resource.Success(listOf(listItem(title = "Basket Putri"))) }

        vm.refresh()

        assertFalse(vm.uiState.value.isLoading)
        advanceUntilIdle()
        assertEquals("Basket Putri", vm.uiState.value.all.single().title)
    }

    // ---------- the search box ----------

    @Test
    fun `typing filters the cards without touching the network`() = clubTest(built) {
        repository.listAnswer = {
            Resource.Success(listOf(listItem(), listItem(id = "club-2", slug = "paskibra", title = "Paskibra")))
        }
        val vm = viewModel()
        advanceUntilIdle()

        vm.onQueryChange("pas")
        advanceUntilIdle()

        assertEquals("pas", vm.uiState.value.query)
        assertEquals(listOf("club-2"), vm.uiState.value.visible.map { it.id })
        assertEquals("the search is client-side", listOf(false), repository.listCalls)
    }

    // ---------- navigation ----------

    /** The id rides along: the detail route an advisor is answered by is keyed by it, not the slug. */
    @Test
    fun `opening a club carries both its slug and its id`() = clubTest(built) {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.openDetail(CLUB_SLUG, CLUB_ID)
        advanceUntilIdle()

        assertEquals(
            listOf(ExtracurricularListEffect.NavigateToDetail(CLUB_SLUG, CLUB_ID)),
            effects,
        )
    }

    // ---------- failure ----------

    /** A failed list is both a state the card area can render and a toast that says it out loud. */
    @Test
    fun `a failed read sets the error and says so`() = clubTest(built) {
        repository.listAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        val effects = record(vm.effect)

        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertTrue(vm.uiState.value.showError)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(
            listOf(ExtracurricularListEffect.ShowToast("Masalah koneksi internet")),
            effects,
        )
    }

    /**
     * `Resource.Error` cannot be built without a message, so the toast's own fallback text is
     * unreachable: whatever the repository said is what the reader is shown, verbatim.
     */
    @Test
    fun `the toast repeats the repository's own message rather than a generic one`() = clubTest(built) {
        repository.listAnswer = { Resource.Error("Terjadi kesalahan: 503") }
        val vm = viewModel()
        val effects = record(vm.effect)

        advanceUntilIdle()

        assertEquals(listOf(ExtracurricularListEffect.ShowToast("Terjadi kesalahan: 503")), effects)
    }

    @Test
    fun `a recovered refresh clears the error card`() = clubTest(built) {
        repository.listAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.showError)

        repository.listAnswer = { Resource.Success(listOf(listItem())) }
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.showError)
    }
}
