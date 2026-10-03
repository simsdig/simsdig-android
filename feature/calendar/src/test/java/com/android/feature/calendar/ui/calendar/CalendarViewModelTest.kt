package com.android.feature.calendar.ui.calendar

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.calendar.FIXED_CLOCK
import com.android.feature.calendar.FakeCalendarRepository
import com.android.feature.calendar.R
import com.android.feature.calendar.TODAY
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.usecase.DeleteEntryUseCase
import com.android.feature.calendar.domain.usecase.GetMonthEntriesUseCase
import com.android.feature.calendar.domain.usecase.PreviewImpactUseCase
import com.android.feature.calendar.entry
import com.android.feature.calendar.impact
import com.android.feature.calendar.navigation.CalendarRoutes
import com.android.feature.calendar.present
import com.android.feature.calendar.record
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeCalendarRepository()
    private val ability = MutableStateFlow(Ability.from(listOf("manage:school-calendar")))
    private val session = mockk<SessionRepository> { every { getAbilityFlow() } returns ability }

    private val christmas = entry(id = "christmas", start = LocalDate.of(2026, 12, 25))
    private val classMeeting = entry(id = "meeting", kind = EntryKind.EVENT, start = LocalDate.of(2026, 12, 14), end = LocalDate.of(2026, 12, 17))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository.entries = { _, _ -> Resource.Success(listOf(classMeeting, christmas)) }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.started(date: String? = null): CalendarViewModel {
        val vm = CalendarViewModel(
            savedStateHandle = SavedStateHandle(listOfNotNull(date?.let { CalendarRoutes.DATE_ARG to it }).toMap()),
            getMonthEntries = GetMonthEntriesUseCase(repository),
            previewImpact = PreviewImpactUseCase(repository),
            deleteEntry = DeleteEntryUseCase(repository),
            sessionRepository = session,
            clock = FIXED_CLOCK,
        )
        advanceUntilIdle()
        return vm
    }

    // ---- what opens ----

    @Test
    fun `it opens on today's month with today selected, reading that month whole`() = runTest {
        val vm = started()

        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
        assertEquals(TODAY, vm.uiState.value.selectedDate)
        assertEquals(listOf(LocalDate.of(2026, 12, 1) to LocalDate.of(2026, 12, 31)), repository.entryReads)
        assertEquals(listOf("meeting"), vm.uiState.value.selectedEntries.map { it.id })
    }

    @Test
    fun `a link with a date opens on that date`() = runTest {
        val vm = started(date = "2027-01-02")

        assertEquals(YearMonth.of(2027, 1), vm.uiState.value.month)
        assertEquals(LocalDate.of(2027, 1, 2), vm.uiState.value.selectedDate)
    }

    @Test
    fun `manage controls follow the permission and go when it is revoked`() = runTest {
        val vm = started()
        assertTrue(vm.uiState.value.canManage)

        ability.value = Ability.EMPTY
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canManage)
        assertFalse(vm.uiState.value.canDelete(christmas))
    }

    @Test
    fun `manage all is a manager too, as on the server`() = runTest {
        ability.value = Ability.from(listOf("manage:all"))

        assertTrue(started().uiState.value.canManage)
    }

    // ---- moving around ----

    @Test
    fun `the next month is read with its first day selected, and Hari ini comes back`() = runTest {
        val vm = started()

        vm.nextMonth()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2027, 1), vm.uiState.value.month)
        assertEquals(LocalDate.of(2027, 1, 1), vm.uiState.value.selectedDate)
        assertEquals(LocalDate.of(2027, 1, 1) to LocalDate.of(2027, 1, 31), repository.entryReads.last())

        vm.goToToday()
        advanceUntilIdle()
        assertEquals(TODAY, vm.uiState.value.selectedDate)
        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
    }

    @Test
    fun `selecting a date shows its entries without reading again`() = runTest {
        val vm = started()

        vm.selectDate(LocalDate.of(2026, 12, 25))

        assertEquals(listOf("christmas"), vm.uiState.value.selectedEntries.map { it.id })
        assertEquals(1, repository.entryReads.size)
    }

    @Test
    fun `back from the form, the saved entry's date is shown, read fresh, with a message`() = runTest {
        val vm = started()
        val effects = record(vm.effect)

        vm.onEntrySaved(LocalDate.of(2027, 1, 5))
        advanceUntilIdle()

        assertEquals(LocalDate.of(2027, 1, 5), vm.uiState.value.selectedDate)
        assertTrue(repository.forcedReads.last())
        assertEquals(CalendarEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_saved)), effects.single())
    }

    @Test
    fun `the FAB adds on the selected date`() = runTest {
        val vm = started()
        val effects = record(vm.effect)

        vm.selectDate(LocalDate.of(2026, 12, 20))
        vm.addEntry()

        assertEquals(CalendarEffect.OpenForm(entryId = null, date = LocalDate.of(2026, 12, 20)), effects.single())
    }

    // ---- deleting ----

    @Test
    fun `a Kegiatan is asked about at once, with no preview`() = runTest {
        val vm = started()
        vm.openEntry("meeting")

        vm.requestDelete()

        assertEquals(PendingDeletion(classMeeting, impact = null), vm.uiState.value.deletion)
        assertTrue(repository.previews.isEmpty())
    }

    @Test
    fun `a Libur is previewed first, and the question carries who is recomputed`() = runTest {
        val released = impact(released = listOf(present(12)))
        repository.impactAnswer = { Resource.Success(released) }
        val vm = started()
        vm.openEntry("christmas")

        vm.requestDelete()
        advanceUntilIdle()

        assertEquals(listOf(ImpactAction.Delete("christmas")), repository.previews)
        assertEquals(released, vm.uiState.value.deletion?.impact)
    }

    @Test
    fun `a delete the server would refuse is explained instead of asked`() = runTest {
        repository.impactAnswer = { Resource.Success(impact(liftsStartedHoliday = true)) }
        val vm = started()
        val effects = record(vm.effect)
        vm.openEntry("christmas")

        vm.requestDelete()
        advanceUntilIdle()

        assertNull(vm.uiState.value.deletion)
        assertEquals(CalendarEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_holiday_started)), effects.single())
    }

    @Test
    fun `a started holiday has no trash, so the request does nothing`() = runTest {
        val started = christmas.copy(hasStarted = true)
        repository.entries = { _, _ -> Resource.Success(listOf(started)) }
        val vm = started()
        vm.openEntry("christmas")

        vm.requestDelete()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canDelete(started))
        assertNull(vm.uiState.value.deletion)
        assertTrue(repository.previews.isEmpty())
    }

    @Test
    fun `Hapus deletes with the manager's confirmation, closes everything and reads again`() = runTest {
        val vm = started()
        vm.openEntry("meeting")
        vm.requestDelete()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("meeting" to true), repository.deletes)
        assertNull(vm.uiState.value.deletion)
        assertNull(vm.uiState.value.openEntry)
        assertTrue(repository.forcedReads.last())
    }

    @Test
    fun `Batal leaves the entry and its sheet as they were`() = runTest {
        val vm = started()
        vm.openEntry("meeting")
        vm.requestDelete()

        vm.cancelDelete()

        assertNull(vm.uiState.value.deletion)
        assertNotNull(vm.uiState.value.openEntry)
        assertTrue(repository.deletes.isEmpty())
    }

    @Test
    fun `the pencil closes the sheet and opens the form on the entry`() = runTest {
        val vm = started()
        val effects = record(vm.effect)
        vm.openEntry("christmas")

        vm.editEntry()

        assertNull(vm.uiState.value.openEntry)
        assertEquals(CalendarEffect.OpenForm(entryId = "christmas", date = christmas.startDate), effects.single())
    }

    @Test
    fun `a failed first read leaves the error for the list to show`() = runTest {
        repository.entries = { _, _ -> Resource.Error("Masalah koneksi internet") }

        val vm = started()

        assertTrue(vm.uiState.value.showError)
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
    }
}
