package com.android.feature.letter.ui.disposition.inbox

import com.android.core.common.Resource
import com.android.feature.letter.FakeDispositionRepository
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

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DispositionInboxViewModel(
        getRoles = GetDispositionRolesUseCase(repository),
        getDispositions = GetDispositionsUseCase(repository),
        getPendingLetters = GetPendingLettersUseCase(repository),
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

        vm.onRowClick("")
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
}
