package com.android.feature.letter.ui.disposition.inbox

import com.android.core.common.Resource
import com.android.feature.letter.FakeDispositionRepository
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.FakeOutgoingLetterRepository
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.usecase.GetLetterApprovalsUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingRolesUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingTasksUseCase
import com.android.feature.letter.letter
import com.android.feature.letter.outgoingItem
import com.android.feature.letter.outgoingRoles
import com.android.feature.letter.dispositionItem
import com.android.feature.letter.domain.model.disposition.DispositionListView
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.usecase.disposition.GetDispositionRolesUseCase
import com.android.feature.letter.domain.usecase.disposition.GetDispositionsUseCase
import com.android.feature.letter.domain.usecase.disposition.GetPendingLettersUseCase
import com.android.feature.letter.incomingLetter
import com.android.feature.letter.record
import com.android.feature.letter.roles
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DispositionInboxViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDispositionRepository()
    private val outgoing = FakeOutgoingLetterRepository().apply { rolesAnswer = { Resource.Error("offline") } }
    private val letters = FakeLetterRepository().apply { approvalsAnswer = { Resource.Error("offline") } }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DispositionInboxViewModel(
        getRoles = GetDispositionRolesUseCase(repository),
        getDispositions = GetDispositionsUseCase(repository),
        getPendingLetters = GetPendingLettersUseCase(repository),
        getOutgoingRoles = GetOutgoingRolesUseCase(outgoing),
        getOutgoingTasks = GetOutgoingTasksUseCase(outgoing),
        getLetterApprovals = GetLetterApprovalsUseCase(letters),
    )

    private fun page(vararg ids: String, number: Int = 1, hasMore: Boolean = false) = Resource.Success(
        DispositionPage(ids.map { dispositionItem(id = "d-$it", letterId = "il-$it") }, number, 40, hasMore),
    )

    @Test
    fun `everyone gets Perlu Ditindaklanjuti and Riwayat, and nothing else`() = runTest(dispatcher) {
        repository.rolesAnswer = { Resource.Success(roles()) }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(InboxTab.HELD, InboxTab.INVOLVED), vm.uiState.value.tabs)
        assertEquals(listOf(Triple(DispositionListView.HELD, false, 1)), repository.listCalls)
    }

    @Test
    fun `the principal sees Menunggu Disposisi and a watcher sees Pantauan`() = runTest(dispatcher) {
        repository.rolesAnswer = { Resource.Success(roles(principal = true)) }
        assertEquals(
            listOf(InboxTab.HELD, InboxTab.INVOLVED, InboxTab.PENDING),
            viewModel().also { advanceUntilIdle() }.uiState.value.tabs,
        )

        repository.rolesAnswer = { Resource.Success(roles(watch = true)) }
        assertEquals(
            listOf(InboxTab.HELD, InboxTab.INVOLVED, InboxTab.MONITOR),
            viewModel().also { advanceUntilIdle() }.uiState.value.tabs,
        )
    }

    @Test
    fun `a tab outside the roles cannot be selected`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onTabSelected(InboxTab.PENDING)
        advanceUntilIdle()

        assertEquals(InboxTab.HELD, vm.uiState.value.selected)
        assertTrue(repository.pendingCalls.isEmpty())
    }

    @Test
    fun `a row maps the subject, instruction, deadline and holder`() = runTest(dispatcher) {
        repository.listAnswer = { _, _, _ -> page("1") }
        val vm = viewModel()
        advanceUntilIdle()

        val row = vm.uiState.value.current.rows.single()
        assertEquals("il-1", row.letterId)
        assertEquals("Undangan rapat", row.subject)
        assertEquals("Tindak lanjuti", row.instruction)
        assertEquals("Batas 27 Nov 2026", row.deadline)
        assertEquals("Pak Budi", row.holder)
        assertEquals("Didisposisi", row.chip?.label)
    }

    @Test
    fun `reaching the end loads the next page and stops when there is no more`() = runTest(dispatcher) {
        repository.listAnswer = { _, _, number ->
            if (number == 1) page("1", "2", number = 1, hasMore = true) else page("3", number = 2, hasMore = false)
        }
        val vm = viewModel()
        advanceUntilIdle()

        vm.onLoadMore()
        advanceUntilIdle()
        vm.onLoadMore()
        advanceUntilIdle()

        assertEquals(listOf("il-1", "il-2", "il-3"), vm.uiState.value.current.rows.map { it.letterId })
        assertFalse(vm.uiState.value.current.hasMore)
        assertEquals(listOf(1, 2), repository.listCalls.map { it.third })
    }

    @Test
    fun `a failed first load shows the error and retry loads again`() = runTest(dispatcher) {
        repository.listAnswer = { _, _, _ -> Resource.Error("Gagal") }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Gagal", vm.uiState.value.current.error)

        repository.listAnswer = { _, _, _ -> page("1") }
        vm.onRetry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.current.error)
        assertEquals(1, vm.uiState.value.current.rows.size)
    }

    @Test
    fun `a failed refresh keeps the rows and says so in a toast`() = runTest(dispatcher) {
        repository.listAnswer = { _, _, _ -> page("1") }
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        repository.listAnswer = { _, _, _ -> Resource.Error("Offline") }
        vm.onRefresh()
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.current.rows.size)
        assertNull(vm.uiState.value.current.error)
        assertEquals(listOf<DispositionInboxEffect>(DispositionInboxEffect.ShowToast("Offline")), effects.toList())
    }

    @Test
    fun `a tab that only ever failed shows the error again after a failed refresh`() = runTest(dispatcher) {
        repository.listAnswer = { _, _, _ -> Resource.Error("Gagal") }
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onRefresh()
        advanceUntilIdle()

        val tab = vm.uiState.value.current
        assertEquals("Gagal", tab.error)
        assertFalse(tab.isLoading)
        assertFalse(tab.isRefreshing)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `a blank letter id never navigates`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onRowClick(InboxTarget.Disposition(""))
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
    }

    @Test
    fun `the roles failing shows an error, and retry brings the tabs back`() = runTest(dispatcher) {
        repository.rolesAnswer = { Resource.Error("Tidak ada koneksi") }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Tidak ada koneksi", vm.uiState.value.rolesError)

        repository.rolesAnswer = { Resource.Success(roles()) }
        vm.onRetry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.rolesError)
        assertEquals(2, vm.uiState.value.tabs.size)
    }

    @Test
    fun `Menunggu Disposisi lists pending letters and Pantauan filters by overdue`() = runTest(dispatcher) {
        repository.rolesAnswer = { Resource.Success(roles(principal = true, watch = true)) }
        repository.pendingAnswer = { Resource.Success(DispositionPage(listOf(incomingLetter(id = "il-9")), 1, 1, false)) }
        val vm = viewModel()
        advanceUntilIdle()

        vm.onTabSelected(InboxTab.PENDING)
        advanceUntilIdle()
        val pending = vm.uiState.value.current.rows.single()
        assertEquals("il-9", pending.letterId)
        assertEquals("Diterima 22 Nov 2026", pending.received)
        assertEquals("Segera", pending.nature)
        assertNull(pending.chip)

        vm.onTabSelected(InboxTab.MONITOR)
        advanceUntilIdle()
        vm.onOverdueChange(true)
        advanceUntilIdle()

        val monitor = repository.listCalls.filter { it.first == DispositionListView.MONITOR }
        assertEquals(listOf(false, true), monitor.map { it.second })
        assertTrue(vm.uiState.value.showsOverdueFilter)
    }

    @Test
    fun `a change below reloads the open tab and marks the others stale`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onTabSelected(InboxTab.INVOLVED)
        advanceUntilIdle()
        val before = repository.listCalls.size

        vm.onDispositionChanged()
        advanceUntilIdle()

        assertEquals(before + 1, repository.listCalls.size)
        assertEquals(DispositionListView.INVOLVED, repository.listCalls.last().first)
        assertFalse(vm.uiState.value.tabStates.getValue(InboxTab.HELD).loaded)

        vm.onTabSelected(InboxTab.HELD)
        advanceUntilIdle()
        assertEquals(before + 2, repository.listCalls.size)
        assertNotNull(vm.uiState.value.tabStates[InboxTab.HELD])
    }

    // ---- SG-497: draft and request tabs ----

    private fun approvals(total: Int, vararg ids: String, number: Int = 1, hasMore: Boolean = false) = Resource.Success(
        DispositionPage(ids.map { letter(id = it, subject = "Pengajuan $it").copy(applicantName = "Fauzan", typeName = "Berkelakuan Baik") }, number, total, hasMore),
    )

    @Test
    fun `without outgoing roles or approvals there are no new tabs`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(InboxTab.HELD, InboxTab.INVOLVED), vm.uiState.value.tabs)
        assertFalse(vm.uiState.value.requestsVisible)
    }

    @Test
    fun `the coordinator sees Pemeriksaan Draf only`() = runTest(dispatcher) {
        outgoing.rolesAnswer = { Resource.Success(outgoingRoles(coordinator = true)) }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(InboxTab.HELD, InboxTab.INVOLVED, InboxTab.REVIEW), vm.uiState.value.tabs)
    }

    @Test
    fun `the principal sees Persetujuan Draf and Pengajuan even when the probe is empty`() = runTest(dispatcher) {
        outgoing.rolesAnswer = { Resource.Success(outgoingRoles(principal = true)) }
        letters.approvalsAnswer = { Resource.Success(DispositionPage(emptyList(), 1, 0, false)) }
        repository.rolesAnswer = { Resource.Success(roles(principal = true)) }
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(
            listOf(InboxTab.HELD, InboxTab.INVOLVED, InboxTab.PENDING, InboxTab.APPROVAL, InboxTab.REQUESTS),
            vm.uiState.value.tabs,
        )
    }

    @Test
    fun `an approver with something waiting sees Pengajuan, one with nothing does not`() = runTest(dispatcher) {
        letters.approvalsAnswer = { approvals(1, "r-1") }
        assertTrue(InboxTab.REQUESTS in viewModel().also { advanceUntilIdle() }.uiState.value.tabs)

        letters.approvalsAnswer = { Resource.Success(DispositionPage(emptyList(), 1, 0, false)) }
        assertFalse(InboxTab.REQUESTS in viewModel().also { advanceUntilIdle() }.uiState.value.tabs)
    }

    @Test
    fun `Pengajuan stays once seen, even when a later probe finds nothing`() = runTest(dispatcher) {
        letters.approvalsAnswer = { approvals(1, "r-1") }
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.requestsVisible)

        letters.approvalsAnswer = { Resource.Success(DispositionPage(emptyList(), 1, 0, false)) }
        vm.loadRoles()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.requestsVisible)
        assertTrue(InboxTab.REQUESTS in vm.uiState.value.tabs)
    }

    @Test
    fun `failing outgoing roles and a failing probe only hide the new tabs`() = runTest(dispatcher) {
        outgoing.rolesAnswer = { Resource.Error("500") }
        letters.approvalsAnswer = { Resource.Error("500") }
        repository.listAnswer = { _, _, _ -> page("1") }
        val vm = viewModel()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.rolesError)
        assertNull(state.outgoingRoles)
        assertEquals(listOf(InboxTab.HELD, InboxTab.INVOLVED), state.tabs)
        assertEquals(1, state.current.rows.size)
    }

    @Test
    fun `Pemeriksaan Draf lists the drafts awaiting review as outgoing rows`() = runTest(dispatcher) {
        outgoing.rolesAnswer = { Resource.Success(outgoingRoles(coordinator = true)) }
        outgoing.tasksAnswer = { _, p -> Resource.Success(DispositionPage(listOf(outgoingItem(id = "ol-7", subject = "Undangan")), p, 1, false)) }
        val vm = viewModel()
        advanceUntilIdle()

        vm.onTabSelected(InboxTab.REVIEW)
        advanceUntilIdle()

        assertEquals(listOf(OutgoingLetterStatus.AWAITING_REVIEW to 1), outgoing.taskCalls)
        val row = vm.uiState.value.current.rows.single()
        assertEquals(InboxTarget.Outgoing("ol-7"), row.target)
        assertEquals("Undangan", row.subject)
        assertEquals("Kepada: Orang tua siswa", row.sender)
        assertEquals("Menunggu pemeriksaan", row.chip?.label)
        assertTrue(row.details.contains("Surat Undangan"))
    }

    @Test
    fun `Persetujuan Draf asks for the drafts awaiting approval`() = runTest(dispatcher) {
        outgoing.rolesAnswer = { Resource.Success(outgoingRoles(principal = true)) }
        val vm = viewModel()
        advanceUntilIdle()

        vm.onTabSelected(InboxTab.APPROVAL)
        advanceUntilIdle()

        assertEquals(listOf(OutgoingLetterStatus.AWAITING_APPROVAL to 1), outgoing.taskCalls)
    }

    @Test
    fun `Pengajuan rows target the request, and the next page loads on demand`() = runTest(dispatcher) {
        // The first call is the probe, which is also page 1.
        letters.approvalsAnswer = { approvals(3, "r-1", "r-2", number = 1, hasMore = true) }
        val vm = viewModel()
        advanceUntilIdle()
        vm.onTabSelected(InboxTab.REQUESTS)
        advanceUntilIdle()

        val rows = vm.uiState.value.current.rows
        assertEquals(listOf(InboxTarget.Request("r-1"), InboxTarget.Request("r-2")), rows.map { it.target })
        assertEquals("Fauzan", rows[0].sender)
        assertEquals("Pengajuan r-1", rows[0].subject)
        assertTrue(rows[0].details.contains("Berkelakuan Baik"))

        letters.approvalsAnswer = { approvals(3, "r-3", number = 2, hasMore = false) }
        vm.onLoadMore()
        advanceUntilIdle()

        assertEquals(listOf("r-1", "r-2", "r-3"), vm.uiState.value.current.rows.map { it.letterId })
        assertEquals(listOf(1, 1, 2), letters.approvalCalls)
    }

    @Test
    fun `a request without an id is left out of Pengajuan, so no two rows share a key`() = runTest(dispatcher) {
        letters.approvalsAnswer = { approvals(3, "", " ", "r-1") }
        val vm = viewModel()
        advanceUntilIdle()
        vm.onTabSelected(InboxTab.REQUESTS)
        advanceUntilIdle()

        assertEquals(listOf(InboxTarget.Request("r-1")), vm.uiState.value.current.rows.map { it.target })
    }

    @Test
    fun `a row routes to the screen of its own entity`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onRowClick(InboxTarget.Disposition("il-1"))
        vm.onRowClick(InboxTarget.Outgoing("ol-1"))
        vm.onRowClick(InboxTarget.Request("r-1"))
        advanceUntilIdle()

        assertEquals(
            listOf<DispositionInboxEffect>(
                DispositionInboxEffect.NavigateToDetail("il-1"),
                DispositionInboxEffect.NavigateToOutgoing("ol-1"),
                DispositionInboxEffect.NavigateToRequest("r-1"),
            ),
            effects.toList(),
        )
    }

    @Test
    fun `a blank id never navigates, whichever entity it belongs to`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val effects = record(vm.effect)

        vm.onRowClick(InboxTarget.Outgoing(""))
        vm.onRowClick(InboxTarget.Request(" "))
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
    }

    @Test
    fun `a tab only the new roles allow cannot be selected without them`() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onTabSelected(InboxTab.REVIEW)
        vm.onTabSelected(InboxTab.REQUESTS)
        advanceUntilIdle()

        assertEquals(InboxTab.HELD, vm.uiState.value.selected)
        assertTrue(outgoing.taskCalls.isEmpty())
    }
}
