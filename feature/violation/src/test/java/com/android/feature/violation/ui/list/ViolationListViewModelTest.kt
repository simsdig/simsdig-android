package com.android.feature.violation.ui.list

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.violation.domain.model.ViolationPage
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationReportFilter
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.usecase.GetViolationReportsUseCase
import com.android.feature.violation.failure
import com.android.feature.violation.pageOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ViolationListViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val getReports = mockk<GetViolationReportsUseCase>()
    private val ability = MutableStateFlow(Ability.from(listOf("submit:violation")))
    private val session = mockk<SessionRepository> { every { getAbilityFlow() } returns ability }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun answer(page: Int, resource: Resource<ViolationPage<ViolationReport>>) {
        every { getReports(any(), page, ViolationRules.DEFAULT_PAGE_SIZE) } returns flow {
            emit(Resource.Loading())
            emit(resource)
        }
    }

    private fun viewModel() = ViolationListViewModel(getReports, session)

    @Test
    fun `cards name the reporter only for a manager, who sees everyone's reports`() {
        answer(1, pageOf("vr_1"))
        val vm = viewModel()
        assertFalse(vm.uiState.value.isManager)

        ability.value = Ability.from(listOf("manage:violation"))

        assertTrue(vm.uiState.value.isManager)
    }

    @Test
    fun `Poin Siswa opens only for a manager`() = kotlinx.coroutines.test.runTest {
        answer(1, pageOf("vr_1"))
        val vm = viewModel()
        val effects = mutableListOf<ViolationListEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.collect { effects += it } }

        vm.openPoints()
        runCurrent()
        assertTrue(effects.isEmpty())

        ability.value = Ability.from(listOf("manage:violation"))
        vm.openPoints()
        runCurrent()
        assertEquals(listOf(ViolationListEffect.NavigateToPoints), effects)
    }

    @Test
    fun `the first page loads on creation and fills the list`() {
        answer(1, pageOf("a", "b", hasMore = true))

        val state = viewModel().uiState.value

        assertEquals(listOf("a", "b"), state.reports.map { it.id })
        assertFalse(state.isLoading)
        assertTrue(state.hasMore)
        assertEquals(1, state.page)
    }

    @Test
    fun `the next page is appended and duplicates across pages are dropped`() {
        answer(1, pageOf("a", "b", hasMore = true))
        answer(2, pageOf("b", "c", page = 2))
        val vm = viewModel()

        vm.loadMore()

        assertEquals(listOf("a", "b", "c"), vm.uiState.value.reports.map { it.id })
        assertFalse(vm.uiState.value.hasMore)
        assertEquals(2, vm.uiState.value.page)
    }

    @Test
    fun `loadMore asks for nothing once the last page landed`() {
        answer(1, pageOf("a"))
        val vm = viewModel()

        vm.loadMore()

        verify(exactly = 1) { getReports(any(), any(), any()) }
    }

    @Test
    fun `a failed next page keeps the rows and shows retry, and the same page is asked again`() {
        answer(1, pageOf("a", hasMore = true))
        answer(2, failure("Masalah koneksi internet"))
        val vm = viewModel()

        vm.loadMore()

        assertEquals(listOf("a"), vm.uiState.value.reports.map { it.id })
        assertEquals("Masalah koneksi internet", vm.uiState.value.loadMoreError)
        assertEquals(1, vm.uiState.value.page)
        assertNull(vm.uiState.value.error)

        answer(2, pageOf("b", page = 2))
        vm.loadMore()

        assertEquals(listOf("a", "b"), vm.uiState.value.reports.map { it.id })
        assertNull(vm.uiState.value.loadMoreError)
        verify(exactly = 2) { getReports(any(), 2, any()) }
    }

    @Test
    fun `a failed first page shows the error and toasts once`() = runTest(dispatcher) {
        answer(1, failure("Gagal"))
        val vm = viewModel()
        val effects = collectEffects(vm)

        runCurrent()

        assertTrue(vm.uiState.value.showsFullScreenError)
        assertEquals(listOf<ViolationListEffect>(ViolationListEffect.ShowToast("Gagal")), effects)
    }

    @Test
    fun `refresh resets to the first page and replaces the rows`() {
        answer(1, pageOf("a", "b", hasMore = true))
        answer(2, pageOf("c", page = 2))
        val vm = viewModel()
        vm.loadMore()
        answer(1, pageOf("z"))

        vm.refresh()

        val state = vm.uiState.value
        assertEquals(listOf("z"), state.reports.map { it.id })
        assertEquals(1, state.page)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun `a refresh that fails keeps the rows on screen`() {
        answer(1, pageOf("a"))
        val vm = viewModel()
        answer(1, failure("Masalah koneksi internet"))

        vm.refresh()

        assertEquals(listOf("a"), vm.uiState.value.reports.map { it.id })
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a search under three characters is not sent`() {
        answer(1, pageOf("a"))
        val vm = viewModel()

        vm.onSearchChange("ab")

        verify(exactly = 1) { getReports(any(), any(), any()) }
        assertEquals("ab", vm.uiState.value.searchQuery)
        assertNull(vm.uiState.value.filter.search)
    }

    @Test
    fun `a search of three characters is trimmed and sent, and clearing it reloads without one`() {
        answer(1, pageOf("a"))
        val vm = viewModel()

        vm.onSearchChange(" abc ")
        verify { getReports(ViolationReportFilter(search = "abc"), 1, any()) }

        vm.onSearchChange("")
        verify(exactly = 2) { getReports(ViolationReportFilter(), 1, any()) }
    }

    @Test
    fun `the status filter and the date range are passed through`() {
        answer(1, pageOf("a"))
        val vm = viewModel()

        vm.onStatusSelected(ViolationStatusFilter.APPROVED)
        vm.onDateFromChange(LocalDate.of(2026, 12, 1))
        vm.onDateToChange(LocalDate.of(2026, 12, 20))

        verify {
            getReports(
                ViolationReportFilter(
                    status = ViolationStatus.APPROVED,
                    from = LocalDate.of(2026, 12, 1),
                    to = LocalDate.of(2026, 12, 20)
                ),
                1,
                any()
            )
        }
    }

    @Test
    fun `a to date before the from date is refused with a toast and nothing is sent`() = runTest(dispatcher) {
        answer(1, pageOf("a"))
        val vm = viewModel()
        vm.onDateFromChange(LocalDate.of(2026, 12, 10))
        val effects = collectEffects(vm)

        vm.onDateToChange(LocalDate.of(2026, 12, 9))
        runCurrent()

        assertNull(vm.uiState.value.dateTo)
        assertEquals(1, effects.size)
        assertTrue(effects.single() is ViolationListEffect.ShowToast)
        verify(exactly = 0) { getReports(match { it.to != null }, any(), any()) }
    }

    @Test
    fun `a from date after the to date is refused too`() {
        answer(1, pageOf("a"))
        val vm = viewModel()
        vm.onDateToChange(LocalDate.of(2026, 12, 10))

        vm.onDateFromChange(LocalDate.of(2026, 12, 11))

        assertNull(vm.uiState.value.dateFrom)
    }

    @Test
    fun `changing the filter drops the old rows while the new first page is on its way`() {
        answer(1, pageOf("a"))
        val vm = viewModel()
        every { getReports(match { it.status == ViolationStatus.REJECTED }, 1, any()) } returns flowOf(Resource.Loading())

        vm.onStatusSelected(ViolationStatusFilter.REJECTED)

        assertTrue(vm.uiState.value.reports.isEmpty())
        assertTrue(vm.uiState.value.isLoading)
    }

    @Test
    fun `opening a report and the form emit their navigation effects`() = runTest(dispatcher) {
        answer(1, pageOf("a"))
        val vm = viewModel()
        val effects = collectEffects(vm)

        vm.openReport("a")
        vm.openReport(" ")
        vm.openCreate()
        runCurrent()

        assertEquals(
            listOf(ViolationListEffect.NavigateToDetail("a"), ViolationListEffect.NavigateToCreate),
            effects
        )
    }

    private fun TestScope.collectEffects(vm: ViolationListViewModel): List<ViolationListEffect> {
        val effects = mutableListOf<ViolationListEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.collect { effects += it } }
        return effects
    }
}
