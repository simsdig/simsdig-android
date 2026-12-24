package com.android.feature.letter.ui.list

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.user.UserRepository
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.FakeOutgoingLetterRepository
import com.android.feature.letter.approvals
import com.android.feature.letter.domain.usecase.GetLetterApprovalsUseCase
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingRolesUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetSharedDocumentsUseCase
import com.android.feature.letter.noApprovals
import com.android.feature.letter.outgoingRoles
import com.android.feature.letter.record
import com.android.feature.letter.silenceAndroidLog
import io.mockk.coEvery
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

/** The Persetujuan tab: who sees it, what its rows carry, and how it pages and reloads. */
@OptIn(ExperimentalCoroutinesApi::class)
class LetterListViewModelApprovalsTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLetterRepository()
    private val outgoing = FakeOutgoingLetterRepository()
    private val users: UserRepository = mockk(relaxed = true)
    private val session: SessionRepository = mockk(relaxed = true) {
        every { getAbilityFlow() } returns MutableStateFlow(Ability.EMPTY)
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

    @Test
    fun `without a request waiting or the principal role there is no Persetujuan tab`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(LetterListTab.REQUESTS, LetterListTab.DOCUMENTS), vm.uiState.value.tabs)
    }

    @Test
    fun `an approver with something waiting sees Persetujuan last, one with nothing does not`() = runTest {
        repository.approvalsAnswer = { approvals(1, "r-1") }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(
            listOf(LetterListTab.REQUESTS, LetterListTab.DOCUMENTS, LetterListTab.APPROVALS),
            vm.uiState.value.tabs,
        )

        repository.approvalsAnswer = { noApprovals() }
        assertFalse(LetterListTab.APPROVALS in viewModel().also { advanceUntilIdle() }.uiState.value.tabs)
    }

    @Test
    fun `the principal sees Persetujuan even when nothing waits`() = runTest {
        outgoing.rolesAnswer = { Resource.Success(outgoingRoles(principal = true)) }
        repository.approvalsAnswer = { noApprovals() }
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(LetterListTab.APPROVALS in vm.uiState.value.tabs)
        vm.selectTab(LetterListTab.APPROVALS)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.approvals.rows.isEmpty())
        assertNull(vm.uiState.value.approvals.error)
    }

    @Test
    fun `a student never asks for approvals or roles`() = runTest {
        coEvery { session.getCachedUserType() } returns "STUDENT"
        outgoing.rolesAnswer = { Resource.Success(outgoingRoles(principal = true)) }
        repository.approvalsAnswer = { approvals(1, "r-1") }
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(repository.approvalCalls.isEmpty())
        assertEquals(0, outgoing.rolesCalls)
        assertEquals(listOf(LetterListTab.REQUESTS, LetterListTab.DOCUMENTS), vm.uiState.value.tabs)
    }

    @Test
    fun `Persetujuan stays once seen, even when a later read finds nothing`() = runTest {
        repository.approvalsAnswer = { approvals(1, "r-1") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectTab(LetterListTab.APPROVALS)

        repository.approvalsAnswer = { noApprovals() }
        vm.refresh()
        advanceUntilIdle()

        assertTrue(LetterListTab.APPROVALS in vm.uiState.value.tabs)
        assertTrue(vm.uiState.value.approvals.rows.isEmpty())
    }

    @Test
    fun `a refresh asks again while the tab is hidden, so a request that arrives later shows it`() = runTest {
        repository.approvalsAnswer = { Resource.Error("Tidak ada koneksi") }
        val vm = viewModel()
        advanceUntilIdle()
        assertFalse(LetterListTab.APPROVALS in vm.uiState.value.tabs)

        repository.approvalsAnswer = { approvals(1, "r-1") }
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(1, 1), repository.approvalCalls)
        assertTrue(LetterListTab.APPROVALS in vm.uiState.value.tabs)
        assertEquals(listOf("r-1"), vm.uiState.value.approvals.rows.map { it.id })
    }

    @Test
    fun `failing roles and a failing probe only hide the tab`() = runTest {
        outgoing.rolesAnswer = { Resource.Error("500") }
        repository.approvalsAnswer = { Resource.Error("404") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
        assertEquals(listOf(LetterListTab.REQUESTS, LetterListTab.DOCUMENTS), vm.uiState.value.tabs)
        assertNull(vm.uiState.value.approvals.error)
    }

    @Test
    fun `a failed probe from the principal still shows the tab, with Coba Lagi after a failed open`() = runTest {
        outgoing.rolesAnswer = { Resource.Success(outgoingRoles(principal = true)) }
        repository.approvalsAnswer = { Resource.Error("offline") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectTab(LetterListTab.APPROVALS)
        advanceUntilIdle()

        assertEquals("offline", vm.uiState.value.approvals.error)

        repository.approvalsAnswer = { approvals(1, "r-1") }
        vm.retryApprovals()
        advanceUntilIdle()

        assertNull(vm.uiState.value.approvals.error)
        assertEquals(listOf("r-1"), vm.uiState.value.approvals.rows.map { it.id })
    }

    @Test
    fun `a failed Persetujuan keeps its error while a pull to refresh asks again`() = runTest {
        outgoing.rolesAnswer = { Resource.Success(outgoingRoles(principal = true)) }
        repository.approvalsAnswer = { Resource.Error("offline") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectTab(LetterListTab.APPROVALS)
        advanceUntilIdle()

        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        repository.approvalsGate = gate
        repository.approvalsAnswer = { approvals(0) }
        vm.refreshApprovals()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.approvals.isRefreshing)
        assertEquals("offline", vm.uiState.value.approvals.error)

        gate.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.uiState.value.approvals.error)
        assertTrue(vm.uiState.value.approvals.rows.isEmpty())
    }

    @Test
    fun `Persetujuan rows carry the card parts, and the next page loads on demand`() = runTest {
        // The probe is also page 1, so the tab opens without a second read.
        repository.approvalsAnswer = { approvals(3, "r-1", "r-2", number = 1, hasMore = true) }
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectTab(LetterListTab.APPROVALS)
        advanceUntilIdle()

        val rows = vm.uiState.value.approvals.rows
        assertEquals(listOf("r-1", "r-2"), rows.map { it.id })
        assertEquals("Fauzan", rows[0].applicant)
        assertEquals("Pengajuan r-1", rows[0].subject)
        assertEquals("Berkelakuan Baik", rows[0].typeName)
        assertTrue(rows[0].submitted.startsWith("Diajukan 27 "))

        repository.approvalsAnswer = { approvals(3, "r-3", number = 2, hasMore = false) }
        vm.loadMoreApprovals()
        advanceUntilIdle()
        vm.loadMoreApprovals()
        advanceUntilIdle()

        assertEquals(listOf("r-1", "r-2", "r-3"), vm.uiState.value.approvals.rows.map { it.id })
        assertEquals(listOf(1, 2), repository.approvalCalls)
    }

    @Test
    fun `a request without an id is left out of Persetujuan`() = runTest {
        repository.approvalsAnswer = { approvals(3, "", " ", "r-1") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectTab(LetterListTab.APPROVALS)
        advanceUntilIdle()

        assertEquals(listOf("r-1"), vm.uiState.value.approvals.rows.map { it.id })
    }

    @Test
    fun `a failed refresh keeps the rows and says so in a toast`() = runTest {
        repository.approvalsAnswer = { approvals(1, "r-1") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()
        vm.selectTab(LetterListTab.APPROVALS)

        repository.approvalsAnswer = { Resource.Error("offline") }
        vm.refreshApprovals()
        advanceUntilIdle()

        assertEquals(listOf("r-1"), vm.uiState.value.approvals.rows.map { it.id })
        assertNull(vm.uiState.value.approvals.error)
        assertTrue(effects.contains(LetterListEffect.ShowToast("offline")))
    }

    @Test
    fun `coming back from a decision reloads Persetujuan`() = runTest {
        repository.approvalsAnswer = { approvals(2, "r-1", "r-2") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectTab(LetterListTab.APPROVALS)

        // Detail Surat pops with the refresh flag after a decision; the screen answers with refresh().
        repository.approvalsAnswer = { approvals(1, "r-2") }
        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf("r-2"), vm.uiState.value.approvals.rows.map { it.id })
    }

    @Test
    fun `tapping a request opens its detail`() = runTest {
        repository.approvalsAnswer = { approvals(1, "r-1") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onApprovalClick(vm.uiState.value.approvals.rows.single())
        advanceUntilIdle()

        assertEquals(listOf(LetterListEffect.NavigateToDetail("r-1")), effects)
    }

    @Test
    fun `Persetujuan cannot be selected while it is hidden`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectTab(LetterListTab.APPROVALS)
        advanceUntilIdle()

        assertEquals(LetterListTab.REQUESTS, vm.uiState.value.selectedTab)
        assertEquals(listOf(1), repository.approvalCalls)
    }
}
