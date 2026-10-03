package com.android.feature.calendar.ui.form

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.feature.calendar.FIXED_CLOCK
import com.android.feature.calendar.FakeCalendarRepository
import com.android.feature.calendar.GURU
import com.android.feature.calendar.R
import com.android.feature.calendar.SISWA
import com.android.feature.calendar.TODAY
import com.android.feature.calendar.domain.model.EntryChanges
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.EntryTarget
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.domain.model.WriteOutcome
import com.android.feature.calendar.domain.usecase.GetEntryUseCase
import com.android.feature.calendar.domain.usecase.GetTargetGroupsUseCase
import com.android.feature.calendar.domain.usecase.PreviewImpactUseCase
import com.android.feature.calendar.domain.usecase.SaveEntryUseCase
import com.android.feature.calendar.entry
import com.android.feature.calendar.impact
import com.android.feature.calendar.navigation.CalendarRoutes
import com.android.feature.calendar.present
import com.android.feature.calendar.record
import com.android.feature.calendar.ui.calendar.CalendarMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

@OptIn(ExperimentalCoroutinesApi::class)
class EntryFormViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeCalendarRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.started(entryId: String? = null, date: String? = "2026-12-20"): EntryFormViewModel {
        val args = buildMap {
            entryId?.let { put(CalendarRoutes.ENTRY_ID_ARG, it) }
            date?.let { put(CalendarRoutes.DATE_ARG, it) }
        }
        val vm = EntryFormViewModel(
            savedStateHandle = SavedStateHandle(args),
            getEntry = GetEntryUseCase(repository),
            getTargetGroups = GetTargetGroupsUseCase(repository),
            previewImpact = PreviewImpactUseCase(repository),
            saveEntry = SaveEntryUseCase(repository),
            clock = FIXED_CLOCK,
        )
        advanceUntilIdle()
        return vm
    }

    // ---- a new entry ----

    @Test
    fun `a new entry starts as a Libur for Semua on the date it was opened from`() = runTest {
        val state = started().uiState.value

        assertEquals(EntryKind.HOLIDAY, state.kind)
        assertTrue(state.allGroups)
        assertEquals(LocalDate.of(2026, 12, 20), state.startDate)
        assertEquals(LocalDate.of(2026, 12, 20), state.endDate)
        assertEquals(listOf(SISWA, GURU), state.groups)
    }

    @Test
    fun `a missing title and a Libur aimed at nobody are both pointed out, and nothing is sent`() = runTest {
        val vm = started()
        vm.setAllGroups(false)

        vm.save()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showTitleError)
        assertTrue(vm.uiState.value.showTargetError)
        assertTrue(repository.previews.isEmpty())
        assertTrue(repository.creates.isEmpty())
    }

    @Test
    fun `a Kegiatan moves nobody, so it is saved with no preview`() = runTest {
        val vm = started()
        val effects = record(vm.effect)
        vm.setKind(EntryKind.EVENT)
        vm.setTitle("Class Meeting")

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.previews.isEmpty())
        assertEquals(EntryKind.EVENT, repository.creates.single().first.kind)
        assertFalse(repository.creates.single().second)
        assertEquals(EntryFormEffect.Saved(LocalDate.of(2026, 12, 20)), effects.single())
    }

    @Test
    fun `a Libur with no effect is previewed, then saved without asking`() = runTest {
        val vm = started()
        vm.setTitle("Libur Banjir")

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.previews.single() is ImpactAction.Create)
        assertNull(vm.uiState.value.confirmation)
        assertEquals(1, repository.creates.size)
    }

    @Test
    fun `a Libur that would delete statuses asks first, and Batal keeps everything filled in`() = runTest {
        val held = impact(held = listOf(present(214)), startsToday = true)
        repository.impactAnswer = { Resource.Success(held) }
        val vm = started()
        vm.setTitle("Libur Banjir")
        vm.setDescription("Banjir")

        vm.save()
        advanceUntilIdle()
        assertEquals(held, vm.uiState.value.confirmation)
        assertTrue(repository.creates.isEmpty())

        vm.cancelConfirmation()

        assertNull(vm.uiState.value.confirmation)
        assertEquals("Libur Banjir", vm.uiState.value.title)
        assertEquals("Banjir", vm.uiState.value.description)
        assertTrue(repository.creates.isEmpty())
    }

    @Test
    fun `Simpan in the question saves with the manager's confirmation`() = runTest {
        repository.impactAnswer = { Resource.Success(impact(held = listOf(present(3)))) }
        val vm = started()
        vm.setTitle("Libur Banjir")
        vm.save()
        advanceUntilIdle()

        vm.confirmSave()
        advanceUntilIdle()

        assertTrue(repository.creates.single().second)
    }

    @Test
    fun `attendance that moved after the preview asks again with the server's numbers`() = runTest {
        val late = impact(held = listOf(present(5)))
        repository.writeAnswer = Resource.Success(WriteOutcome.NeedsConfirmation(late))
        val vm = started()
        vm.setTitle("Libur Banjir")

        vm.save()
        advanceUntilIdle()

        assertEquals(late, vm.uiState.value.confirmation)
    }

    @Test
    fun `a save the server would refuse is explained and not sent`() = runTest {
        repository.impactAnswer = { Resource.Success(impact(liftsStartedHoliday = true)) }
        val vm = started()
        val effects = record(vm.effect)
        vm.setTitle("Libur Banjir")

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.creates.isEmpty())
        assertEquals(EntryFormEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_holiday_started)), effects.single())
    }

    // ---- the fields ----

    @Test
    fun `Semua and the groups exclude each other`() = runTest {
        val vm = started()

        vm.setGroup(SISWA.id, true)
        assertFalse(vm.uiState.value.allGroups)
        assertEquals(setOf(SISWA.id), vm.uiState.value.groupIds)

        vm.setAllGroups(true)
        assertTrue(vm.uiState.value.allGroups)
        assertTrue(vm.uiState.value.groupIds.isEmpty())
    }

    @Test
    fun `a start after the end pulls the end along, and an end before the start stops at it`() = runTest {
        val vm = started()

        vm.setStartDate(LocalDate.of(2026, 12, 24))
        assertEquals(LocalDate.of(2026, 12, 24), vm.uiState.value.endDate)

        vm.setEndDate(LocalDate.of(2026, 12, 1))
        assertEquals(LocalDate.of(2026, 12, 24), vm.uiState.value.endDate)
    }

    // ---- editing ----

    private val semesterBreak = entry(
        id = "break",
        title = "Libur Semester Ganjil",
        start = LocalDate.of(2026, 12, 21),
        end = LocalDate.of(2027, 1, 2),
        target = EntryTarget(allGroups = false, groups = listOf(SISWA, TargetGroup("g-old", "Kelompok Lama"))),
    )

    @Test
    fun `an edit is filled from the stored entry, keeping a target group that no longer qualifies`() = runTest {
        repository.entry = { Resource.Success(semesterBreak) }

        val state = started(entryId = "break").uiState.value

        assertEquals("Libur Semester Ganjil", state.title)
        assertEquals(setOf(SISWA.id, "g-old"), state.groupIds)
        assertEquals(listOf(SISWA.id, GURU.id, "g-old"), state.groups.map { it.id })
    }

    @Test
    fun `an untouched edit just closes`() = runTest {
        repository.entry = { Resource.Success(semesterBreak) }
        val vm = started(entryId = "break")
        val effects = record(vm.effect)

        vm.save()
        advanceUntilIdle()

        assertEquals(EntryFormEffect.Close, effects.single())
        assertTrue(repository.updates.isEmpty())
    }

    @Test
    fun `a title fix is sent alone, with no preview`() = runTest {
        repository.entry = { Resource.Success(semesterBreak) }
        val vm = started(entryId = "break")
        vm.setTitle("Libur Akhir Semester")

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.previews.isEmpty())
        assertEquals(Triple("break", EntryChanges(title = "Libur Akhir Semester"), false), repository.updates.single())
    }

    @Test
    fun `moving a Libur's dates is previewed with only the moved date`() = runTest {
        repository.entry = { Resource.Success(semesterBreak) }
        val vm = started(entryId = "break")
        vm.setEndDate(LocalDate.of(2027, 1, 4))

        vm.save()
        advanceUntilIdle()

        assertEquals(ImpactAction.Update("break", EntryChanges(endDate = LocalDate.of(2027, 1, 4))), repository.previews.single())
    }

    @Test
    fun `a started holiday lets the title change but not its kind, dates or target`() = runTest {
        repository.entry = { Resource.Success(semesterBreak.copy(startDate = TODAY, hasStarted = true)) }
        val vm = started(entryId = "break")

        vm.setKind(EntryKind.EVENT)
        vm.setStartDate(TODAY.plusDays(3))
        vm.setEndDate(TODAY.plusDays(9))
        vm.setAllGroups(true)
        vm.setGroup(GURU.id, true)
        vm.setTitle("Libur Banjir Susulan")

        val state = vm.uiState.value
        assertTrue(state.isLocked)
        assertEquals(EntryKind.HOLIDAY, state.kind)
        assertEquals(TODAY, state.startDate)
        assertFalse(state.allGroups)
        assertEquals("Libur Banjir Susulan", state.title)
    }

    @Test
    fun `an entry that cannot be read leaves the form unsavable with the reason`() = runTest {
        repository.entry = { Resource.Error("Data kalender tidak ditemukan (E-420003)") }
        val vm = started(entryId = "gone")

        vm.save()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isReady)
        assertEquals("Data kalender tidak ditemukan (E-420003)", vm.uiState.value.loadError)
        assertTrue(repository.updates.isEmpty())
    }
}
