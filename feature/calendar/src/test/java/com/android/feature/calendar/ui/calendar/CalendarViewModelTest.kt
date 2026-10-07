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
import com.android.feature.calendar.domain.model.WriteOutcome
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
import kotlinx.coroutines.CompletableDeferred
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
    private val handle = SavedStateHandle()

    private val christmas = entry(id = "christmas", start = LocalDate.of(2026, 12, 25))
    private val semesterBreak = entry(id = "break", start = LocalDate.of(2026, 12, 21), end = LocalDate.of(2027, 1, 2))
    private val classMeeting = entry(id = "meeting", kind = EntryKind.EVENT, start = LocalDate.of(2026, 12, 14), end = LocalDate.of(2026, 12, 17))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository.entries = { _, _ -> Resource.Success(listOf(classMeeting, semesterBreak, christmas)) }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.started(date: String? = null): CalendarViewModel {
        date?.let { handle[CalendarRoutes.DATE_ARG] = it }
        val vm = CalendarViewModel(
            savedStateHandle = handle,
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
    fun `it opens on today's month with today selected and no modal, reading that month whole`() = runTest {
        val vm = started()

        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
        assertEquals(TODAY, vm.uiState.value.selectedDate)
        assertNull(vm.uiState.value.dialogDate)
        assertEquals(listOf(LocalDate.of(2026, 12, 1) to LocalDate.of(2026, 12, 31)), repository.entryReads)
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
        assertFalse(vm.uiState.value.canEdit(christmas))
        assertFalse(vm.uiState.value.canDelete(christmas))
    }

    @Test
    fun `manage all is a manager too, as on the server`() = runTest {
        ability.value = Ability.from(listOf("manage:all"))

        assertTrue(started().uiState.value.canManage)
    }

    // ---- the date modal ----

    @Test
    fun `a date with entries opens its modal listing every entry covering it`() = runTest {
        val vm = started()

        vm.selectDate(LocalDate.of(2026, 12, 25))

        assertEquals(LocalDate.of(2026, 12, 25), vm.uiState.value.dialogDate)
        assertEquals(listOf("break", "christmas"), vm.uiState.value.dialogEntries.map { it.id })
    }

    @Test
    fun `a date without entries is selected and opens nothing`() = runTest {
        val vm = started()

        vm.selectDate(LocalDate.of(2026, 12, 19))

        assertEquals(LocalDate.of(2026, 12, 19), vm.uiState.value.selectedDate)
        assertNull(vm.uiState.value.dialogDate)
        assertEquals(1, repository.entryReads.size)
    }

    @Test
    fun `a Kegiatan and a Libur still ahead offer both the pencil and the trash`() = runTest {
        val state = started().uiState.value

        assertTrue(state.canEdit(christmas))
        assertTrue(state.canDelete(christmas))
        assertTrue(state.canEdit(classMeeting))
        assertTrue(state.canDelete(classMeeting))
    }

    @Test
    fun `a started Libur keeps the pencil but not the trash, and asking to delete it does nothing`() = runTest {
        val started = christmas.copy(hasStarted = true)
        repository.entries = { _, _ -> Resource.Success(listOf(started)) }
        val vm = started()
        val effects = record(vm.effect)
        vm.selectDate(started.startDate)

        vm.requestDelete(started.id)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canEdit(started))
        assertFalse(vm.uiState.value.canDelete(started))
        assertTrue(effects.isEmpty())
        assertNull(vm.uiState.value.deletion)
        assertTrue(repository.previews.isEmpty())
        assertTrue(repository.deletes.isEmpty())
    }

    @Test
    fun `the pencil on a started Libur opens the form on it`() = runTest {
        val started = christmas.copy(hasStarted = true)
        repository.entries = { _, _ -> Resource.Success(listOf(started)) }
        val vm = started()
        val effects = record(vm.effect)
        vm.selectDate(started.startDate)

        vm.editEntry(started.id)

        assertNull(vm.uiState.value.dialogDate)
        assertEquals(CalendarEffect.OpenForm(entryId = started.id, date = started.startDate), effects.single())
    }

    @Test
    fun `without manage rights a started Libur shows no icons, and the pencil does nothing`() = runTest {
        ability.value = Ability.EMPTY
        val started = christmas.copy(hasStarted = true)
        repository.entries = { _, _ -> Resource.Success(listOf(started)) }
        val vm = started()
        val effects = record(vm.effect)
        vm.selectDate(started.startDate)

        vm.editEntry(started.id)
        vm.requestDelete(started.id)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.canEdit(started))
        assertFalse(vm.uiState.value.canDelete(started))
        assertTrue(effects.isEmpty())
        assertTrue(repository.previews.isEmpty())
    }

    @Test
    fun `the pencil closes the modal and opens the form on the entry`() = runTest {
        val vm = started()
        val effects = record(vm.effect)
        vm.selectDate(LocalDate.of(2026, 12, 25))

        vm.editEntry("christmas")

        assertNull(vm.uiState.value.dialogDate)
        assertEquals(CalendarEffect.OpenForm(entryId = "christmas", date = christmas.startDate), effects.single())
    }

    // ---- moving around ----

    @Test
    fun `the next month is read and selects nothing in it, and Hari ini comes back`() = runTest {
        val vm = started()

        vm.nextMonth()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2027, 1), vm.uiState.value.month)
        assertEquals(TODAY, vm.uiState.value.selectedDate)
        assertNull(vm.uiState.value.selectionOnGrid)
        assertEquals(LocalDate.of(2027, 1, 1) to LocalDate.of(2027, 1, 31), repository.entryReads.last())

        vm.goToToday()
        advanceUntilIdle()
        assertEquals(TODAY, vm.uiState.value.selectedDate)
        assertEquals(TODAY, vm.uiState.value.selectionOnGrid)
        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
    }

    @Test
    fun `a month move keeps the tapped date, drawn again when its month comes back`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 19))

        vm.nextMonth()
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 19), vm.uiState.value.selectedDate)
        assertNull(vm.uiState.value.selectionOnGrid)

        vm.previousMonth()
        vm.previousMonth()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 11), vm.uiState.value.month)
        assertNull(vm.uiState.value.selectionOnGrid)

        vm.nextMonth()
        advanceUntilIdle()
        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
        assertEquals(LocalDate.of(2026, 12, 19), vm.uiState.value.selectionOnGrid)
    }

    @Test
    fun `Hari ini selects today even when the tapped date was elsewhere`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 19))
        vm.nextMonth()
        advanceUntilIdle()

        vm.goToToday()
        advanceUntilIdle()

        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
        assertEquals(TODAY, vm.uiState.value.selectedDate)
    }

    @Test
    fun `Hari ini after a failed read reads again instead of showing an empty month`() = runTest {
        repository.entries = { _, _ -> Resource.Error("Masalah koneksi internet") }
        val vm = started()
        assertTrue(vm.uiState.value.showError)

        repository.entries = { _, _ -> Resource.Success(listOf(classMeeting)) }
        vm.goToToday()
        advanceUntilIdle()

        assertEquals(2, repository.entryReads.size)
        assertFalse(vm.uiState.value.showError)
        assertEquals(listOf("meeting"), vm.uiState.value.entries.map { it.id })
    }

    @Test
    fun `a month left while its read is out does not overwrite the month shown`() = runTest {
        repository.entries = { from, _ ->
            Resource.Success(if (from.monthValue == 12) listOf(classMeeting, christmas) else listOf(semesterBreak))
        }
        val slowDecember = CompletableDeferred<Unit>()
        repository.entriesGates[LocalDate.of(2026, 12, 1)] = slowDecember
        val vm = started()

        vm.nextMonth()
        advanceUntilIdle()
        slowDecember.complete(Unit)
        advanceUntilIdle()

        assertEquals(YearMonth.of(2027, 1), vm.uiState.value.month)
        assertEquals(listOf("break"), vm.uiState.value.entries.map { it.id })
    }

    @Test
    fun `the FAB adds on the selected date`() = runTest {
        val vm = started()
        val effects = record(vm.effect)

        vm.selectDate(LocalDate.of(2026, 12, 19))
        vm.addEntry()

        assertEquals(CalendarEffect.OpenForm(entryId = null, date = LocalDate.of(2026, 12, 19)), effects.single())
    }

    @Test
    fun `the FAB in another month adds on its 1st, not on the selection left behind`() = runTest {
        val vm = started()
        val effects = record(vm.effect)
        vm.selectDate(LocalDate.of(2026, 12, 19))
        vm.nextMonth()
        vm.nextMonth()
        advanceUntilIdle()

        vm.addEntry()

        assertEquals(CalendarEffect.OpenForm(entryId = null, date = LocalDate.of(2027, 2, 1)), effects.single())
    }

    @Test
    fun `the FAB in the current month with the selection elsewhere adds on today`() = runTest {
        val vm = started(date = "2027-01-02")
        val effects = record(vm.effect)
        vm.previousMonth()
        advanceUntilIdle()

        vm.addEntry()

        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
        assertEquals(LocalDate.of(2027, 1, 2), vm.uiState.value.selectedDate)
        assertEquals(CalendarEffect.OpenForm(entryId = null, date = TODAY), effects.single())
    }

    // ---- back from the form ----

    @Test
    fun `a saved entry in another month is shown on its date, read fresh, spinning meanwhile`() = runTest {
        val vm = started()
        val effects = record(vm.effect)
        val slowJanuary = CompletableDeferred<Unit>()
        repository.entriesGates[LocalDate.of(2027, 1, 1)] = slowJanuary

        handle[CalendarRoutes.SAVED_END_DATE_KEY] = "2027-01-06"
        handle[CalendarRoutes.SAVED_DATE_KEY] = "2027-01-05"
        advanceUntilIdle()

        assertEquals(YearMonth.of(2027, 1), vm.uiState.value.month)
        assertEquals(LocalDate.of(2027, 1, 5), vm.uiState.value.selectedDate)
        assertTrue(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshing)
        assertTrue(repository.forcedReads.last())
        assertEquals(CalendarEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_saved)), effects.single())
        assertNull(handle[CalendarRoutes.SAVED_DATE_KEY])
        assertNull(handle[CalendarRoutes.SAVED_END_DATE_KEY])

        slowJanuary.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `a saved entry covering the selection keeps it`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 25))
        vm.closeDialog()

        handle[CalendarRoutes.SAVED_END_DATE_KEY] = "2026-12-27"
        handle[CalendarRoutes.SAVED_DATE_KEY] = "2026-12-24"
        advanceUntilIdle()

        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
        assertEquals(LocalDate.of(2026, 12, 25), vm.uiState.value.selectedDate)
        assertTrue(repository.forcedReads.last())
    }

    @Test
    fun `a saved entry not covering the selection selects its first date`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 19))

        handle[CalendarRoutes.SAVED_END_DATE_KEY] = "2026-12-24"
        handle[CalendarRoutes.SAVED_DATE_KEY] = "2026-12-22"
        advanceUntilIdle()

        assertEquals(LocalDate.of(2026, 12, 22), vm.uiState.value.selectedDate)
        assertEquals(LocalDate.of(2026, 12, 22), vm.uiState.value.selectionOnGrid)
    }

    @Test
    fun `a saved entry with no last date is taken as a single day`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 19))

        handle[CalendarRoutes.SAVED_DATE_KEY] = "2026-12-19"
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 19), vm.uiState.value.selectedDate)

        handle[CalendarRoutes.SAVED_DATE_KEY] = "2026-12-18"
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 18), vm.uiState.value.selectedDate)
    }

    @Test
    fun `a saved entry brings its month forward and keeps a selection it covers`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 19))
        vm.nextMonth()
        advanceUntilIdle()

        handle[CalendarRoutes.SAVED_END_DATE_KEY] = "2026-12-20"
        handle[CalendarRoutes.SAVED_DATE_KEY] = "2026-12-18"
        advanceUntilIdle()

        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
        assertEquals(LocalDate.of(2026, 12, 19), vm.uiState.value.selectionOnGrid)
    }

    // ---- deleting ----

    @Test
    fun `a Kegiatan is asked about at once, and its delete carries no confirmation`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 14))

        vm.requestDelete("meeting")
        assertEquals(PendingDeletion(classMeeting, impact = null), vm.uiState.value.deletion)
        assertTrue(repository.previews.isEmpty())

        vm.confirmDelete()
        advanceUntilIdle()
        assertEquals(listOf("meeting" to false), repository.deletes)
    }

    @Test
    fun `a Libur is previewed first, and Hapus confirms the impact the question showed`() = runTest {
        val released = impact(released = listOf(present(12)))
        repository.impactAnswer = { Resource.Success(released) }
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 25))

        vm.requestDelete("christmas")
        advanceUntilIdle()
        assertEquals(listOf(ImpactAction.Delete("christmas")), repository.previews)
        assertEquals(released, vm.uiState.value.deletion?.impact)

        vm.confirmDelete()
        advanceUntilIdle()
        assertEquals(listOf("christmas" to true), repository.deletes)
    }

    @Test
    fun `a Libur whose preview needs no confirmation is deleted leaving the server its last check`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 25))
        vm.requestDelete("christmas")
        advanceUntilIdle()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("christmas" to false), repository.deletes)
    }

    @Test
    fun `attendance that moved since the preview asks again with the server's numbers`() = runTest {
        val late = impact(released = listOf(present(3)))
        repository.writeAnswer = Resource.Success(WriteOutcome.NeedsConfirmation(late))
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 25))
        vm.requestDelete("christmas")
        advanceUntilIdle()

        vm.confirmDelete()
        advanceUntilIdle()

        assertEquals(late, vm.uiState.value.deletion?.impact)
        assertFalse(vm.uiState.value.isDeleting)
    }

    @Test
    fun `a delete the server would refuse is explained instead of asked`() = runTest {
        repository.impactAnswer = { Resource.Success(impact(liftsStartedHoliday = true)) }
        val vm = started()
        val effects = record(vm.effect)
        vm.selectDate(LocalDate.of(2026, 12, 25))

        vm.requestDelete("christmas")
        advanceUntilIdle()

        assertNull(vm.uiState.value.deletion)
        assertEquals(CalendarEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_holiday_started)), effects.single())
    }

    @Test
    fun `a modal closed while the delete preview is out asks nothing afterwards`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 25))

        vm.requestDelete("christmas")
        vm.closeDialog()
        advanceUntilIdle()

        assertNull(vm.uiState.value.deletion)
        assertFalse(vm.uiState.value.isDeleting)
    }

    @Test
    fun `Batal cannot call back a delete that is already out`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 14))
        vm.requestDelete("meeting")

        vm.confirmDelete()
        vm.cancelDelete()
        assertTrue(vm.uiState.value.deletion != null)

        advanceUntilIdle()
        assertEquals(listOf("meeting" to false), repository.deletes)
    }

    @Test
    fun `Hapus drops the entry at once, keeps the modal for what is left, and reads again`() = runTest {
        val vm = started()
        val effects = record(vm.effect)
        vm.selectDate(LocalDate.of(2026, 12, 25))
        vm.requestDelete("christmas")
        advanceUntilIdle()
        repository.entries = { _, _ -> Resource.Success(listOf(classMeeting, semesterBreak)) }

        vm.confirmDelete()
        advanceUntilIdle()

        assertNull(vm.uiState.value.deletion)
        assertEquals(LocalDate.of(2026, 12, 25), vm.uiState.value.dialogDate)
        assertEquals(listOf("break"), vm.uiState.value.dialogEntries.map { it.id })
        assertTrue(repository.forcedReads.last())
        assertEquals(CalendarEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_deleted)), effects.single())
    }

    @Test
    fun `deleting the last entry of a date closes its modal`() = runTest {
        val vm = started()
        vm.selectDate(LocalDate.of(2026, 12, 14))
        vm.requestDelete("meeting")

        vm.confirmDelete()
        advanceUntilIdle()

        assertNull(vm.uiState.value.dialogDate)
    }

    @Test
    fun `a failed delete says why and leaves the entry`() = runTest {
        repository.writeAnswer = Resource.Error("Terjadi kesalahan server")
        val vm = started()
        val effects = record(vm.effect)
        vm.selectDate(LocalDate.of(2026, 12, 14))
        vm.requestDelete("meeting")

        vm.confirmDelete()
        advanceUntilIdle()

        assertNull(vm.uiState.value.deletion)
        assertEquals(listOf("meeting"), vm.uiState.value.dialogEntries.map { it.id })
        assertEquals(CalendarEffect.ShowMessage(CalendarMessage.Text("Terjadi kesalahan server")), effects.single())
    }

    @Test
    fun `a failed first read leaves the error for the area under the month`() = runTest {
        repository.entries = { _, _ -> Resource.Error("Masalah koneksi internet") }

        val vm = started()

        assertTrue(vm.uiState.value.showError)
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
    }
}
