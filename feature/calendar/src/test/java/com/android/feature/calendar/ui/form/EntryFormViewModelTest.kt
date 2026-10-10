package com.android.feature.calendar.ui.form

import androidx.lifecycle.SavedStateHandle
import com.android.core.common.Resource
import com.android.feature.calendar.FIXED_CLOCK
import com.android.feature.calendar.FakeCalendarRepository
import com.android.feature.calendar.GURU
import com.android.feature.calendar.R
import com.android.feature.calendar.SISWA
import com.android.feature.calendar.domain.model.EntryChanges
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.EntryTarget
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.model.TargetChange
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
    fun `a Kegiatan moves nobody, so it is saved with no preview and the form stays busy while it closes`() = runTest {
        val vm = started()
        val effects = record(vm.effect)
        vm.setKind(EntryKind.EVENT)
        vm.setTitle("Class Meeting")

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.previews.isEmpty())
        assertEquals(EntryKind.EVENT, repository.creates.single().first.kind)
        assertFalse(repository.creates.single().second)
        assertEquals(EntryFormEffect.Saved(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 20)), effects.single())
        assertTrue(vm.uiState.value.isSaving)
    }

    @Test
    fun `the saved dates are the ones the server stored`() = runTest {
        repository.writeAnswer = Resource.Success(
            WriteOutcome.Done(entry(start = LocalDate.of(2026, 12, 22), end = LocalDate.of(2026, 12, 24))),
        )
        val vm = started()
        val effects = record(vm.effect)
        vm.setKind(EntryKind.EVENT)
        vm.setTitle("Class Meeting")

        vm.save()
        advanceUntilIdle()

        assertEquals(EntryFormEffect.Saved(LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 24)), effects.single())
    }

    @Test
    fun `a Libur with no effect is previewed, then saved without the manager's confirmation`() = runTest {
        val vm = started()
        vm.setTitle("Libur Banjir")

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.previews.single() is ImpactAction.Create)
        assertNull(vm.uiState.value.confirmation)
        assertFalse(repository.creates.single().second)
    }

    @Test
    fun `a Libur that would delete statuses asks first, and Batal keeps everything filled in`() = runTest {
        val held = impact(held = listOf(present(214)), startsToday = true)
        repository.impactAnswer = { Resource.Success(held) }
        val vm = started()
        vm.setTitle("Libur Banjir")
        vm.setGroup(SISWA.id, true)

        vm.save()
        advanceUntilIdle()
        assertEquals(held, vm.uiState.value.confirmation?.impact)
        assertTrue(repository.creates.isEmpty())

        vm.cancelConfirmation()

        assertNull(vm.uiState.value.confirmation)
        assertEquals("Libur Banjir", vm.uiState.value.title)
        assertEquals(setOf(SISWA.id), vm.uiState.value.groupIds)
        assertTrue(repository.creates.isEmpty())
    }

    @Test
    fun `Simpan in the question saves with the manager's confirmation, once however often it is tapped`() = runTest {
        repository.impactAnswer = { Resource.Success(impact(held = listOf(present(3)))) }
        val vm = started()
        vm.setTitle("Libur Banjir")
        vm.save()
        advanceUntilIdle()

        vm.confirmSave()
        vm.confirmSave()
        advanceUntilIdle()

        assertTrue(repository.creates.single().second)
    }

    @Test
    fun `what is confirmed is what was previewed, even if the fields are touched meanwhile`() = runTest {
        repository.impactAnswer = { Resource.Success(impact(held = listOf(present(3)))) }
        val vm = started()
        vm.setTitle("Libur Banjir")

        vm.save()
        // Edits while the preview is out, and while the question is shown, take no effect.
        vm.setEndDate(LocalDate.of(2026, 12, 31))
        advanceUntilIdle()
        vm.setTitle("Libur Lain")
        vm.setAllGroups(false)
        assertEquals("Libur Banjir", vm.uiState.value.title)
        assertEquals(LocalDate.of(2026, 12, 20), vm.uiState.value.endDate)
        assertTrue(vm.uiState.value.allGroups)
        vm.confirmSave()
        advanceUntilIdle()

        val (written, confirm) = repository.creates.single()
        assertTrue(confirm)
        assertEquals("Libur Banjir", written.title)
        assertEquals(LocalDate.of(2026, 12, 20), written.endDate)
        assertTrue(written.allGroups)
        assertEquals(written, (repository.previews.single() as ImpactAction.Create).draft)
    }

    @Test
    fun `attendance that moved after the preview asks again, and the answer sends the same draft`() = runTest {
        val late = impact(held = listOf(present(5)))
        repository.writeAnswer = Resource.Success(WriteOutcome.NeedsConfirmation(late))
        val vm = started()
        vm.setTitle("Libur Banjir")

        vm.save()
        advanceUntilIdle()
        assertEquals(late, vm.uiState.value.confirmation?.impact)
        assertFalse(vm.uiState.value.isSaving)

        repository.writeAnswer = Resource.Success(WriteOutcome.Done(null))
        vm.confirmSave()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.creates.map { it.second })
        assertEquals(repository.creates[0].first, repository.creates[1].first)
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
        assertFalse(vm.uiState.value.isSaving)
        assertEquals(EntryFormEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_holiday_started)), effects.single())
    }

    @Test
    fun `a failed preview frees the form and says why`() = runTest {
        repository.impactAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = started()
        val effects = record(vm.effect)
        vm.setTitle("Libur Banjir")

        vm.save()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isSaving)
        assertTrue(vm.uiState.value.isEditable)
        assertEquals(EntryFormEffect.ShowMessage(CalendarMessage.Text("Masalah koneksi internet")), effects.single())
    }

    @Test
    fun `a failed save with no explanation falls back to our own words`() = runTest {
        repository.writeAnswer = Resource.Error("")
        val vm = started()
        val effects = record(vm.effect)
        vm.setKind(EntryKind.EVENT)
        vm.setTitle("Class Meeting")

        vm.save()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isSaving)
        assertEquals(EntryFormEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_form_load_failed)), effects.single())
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

    @Test
    fun `failed groups are said, and only they are read again`() = runTest {
        repository.groups = Resource.Error("Masalah koneksi internet")
        val vm = started()
        assertEquals("Masalah koneksi internet", vm.uiState.value.groupsError)

        repository.groups = Resource.Success(listOf(SISWA))
        vm.retryGroups()
        advanceUntilIdle()

        assertNull(vm.uiState.value.groupsError)
        assertEquals(listOf(SISWA), vm.uiState.value.groups)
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
    fun `turning a Kegiatan into a Libur is previewed, with the target it now needs`() = runTest {
        repository.entry = { Resource.Success(entry(id = "meeting", kind = EntryKind.EVENT, title = "Class Meeting")) }
        val vm = started(entryId = "meeting")
        vm.setKind(EntryKind.HOLIDAY)

        vm.save()
        advanceUntilIdle()

        val changes = (repository.previews.single() as ImpactAction.Update).changes
        assertEquals(EntryKind.HOLIDAY, changes.kind)
        assertEquals(TargetChange(allGroups = true, groupIds = emptySet()), changes.target)
    }

    @Test
    fun `turning a Libur into a Kegiatan is previewed too, since it lifts the holiday`() = runTest {
        repository.entry = { Resource.Success(semesterBreak) }
        val vm = started(entryId = "break")
        vm.setKind(EntryKind.EVENT)

        vm.save()
        advanceUntilIdle()

        assertEquals(ImpactAction.Update("break", EntryChanges(kind = EntryKind.EVENT)), repository.previews.single())
    }

    // ---- a started Libur ----

    private val startedBreak = semesterBreak.copy(startDate = LocalDate.of(2026, 12, 14), hasStarted = true)

    @Test
    fun `a started Libur opens locked to its title, and only a Kegiatan or a Libur ahead does not`() = runTest {
        repository.entry = { Resource.Success(startedBreak) }
        val locked = started(entryId = "break").uiState.value

        assertTrue(locked.isLockedToTitle)
        assertTrue(locked.isEditable)
        assertFalse(locked.isDetailEditable)

        repository.entry = { Resource.Success(semesterBreak) }
        assertFalse(started(entryId = "break").uiState.value.isLockedToTitle)
        repository.entry = { Resource.Success(entry(id = "meeting", kind = EntryKind.EVENT, title = "Class Meeting")) }
        assertFalse(started(entryId = "meeting").uiState.value.isLockedToTitle)
        assertFalse(started().uiState.value.isLockedToTitle)
    }

    @Test
    fun `the kind, the dates and the groups of a started Libur take no input, and the title does`() = runTest {
        repository.entry = { Resource.Success(startedBreak) }
        val vm = started(entryId = "break")
        val before = vm.uiState.value

        vm.setKind(EntryKind.EVENT)
        vm.setStartDate(LocalDate.of(2026, 12, 15))
        vm.setEndDate(LocalDate.of(2027, 1, 9))
        vm.setAllGroups(true)
        vm.setGroup(GURU.id, true)
        vm.setGroup(SISWA.id, false)
        vm.setTitle("Libur Akhir Semester")

        val after = vm.uiState.value
        assertEquals(before.copy(title = "Libur Akhir Semester"), after)
    }

    @Test
    fun `renaming a started Libur sends the title alone, with no preview`() = runTest {
        repository.entry = { Resource.Success(startedBreak) }
        val vm = started(entryId = "break")
        val effects = record(vm.effect)
        vm.setTitle("  Libur Akhir Semester ")

        vm.save()
        advanceUntilIdle()

        assertTrue(repository.previews.isEmpty())
        assertEquals(Triple("break", EntryChanges(title = "Libur Akhir Semester"), false), repository.updates.single())
        assertEquals(EntryFormEffect.Saved(startedBreak.startDate, startedBreak.endDate), effects.single())
    }

    @Test
    fun `a started Libur saves only its title even with a target the form could not ask for`() = runTest {
        repository.entry = { Resource.Success(startedBreak.copy(target = EntryTarget(allGroups = false, groups = emptyList()))) }
        val vm = started(entryId = "break")
        vm.setTitle("Libur Akhir Semester")

        vm.save()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showTargetError)
        assertTrue(repository.previews.isEmpty())
        assertEquals(EntryChanges(title = "Libur Akhir Semester"), repository.updates.single().second)
    }

    @Test
    fun `an untouched started Libur just closes, and a blank title is still pointed out`() = runTest {
        repository.entry = { Resource.Success(startedBreak) }
        val vm = started(entryId = "break")
        val effects = record(vm.effect)

        vm.save()
        advanceUntilIdle()
        assertEquals(EntryFormEffect.Close, effects.single())

        vm.setTitle(" ")
        vm.save()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.showTitleError)
        assertTrue(repository.updates.isEmpty())
    }

    @Test
    fun `an entry that cannot be read leaves the form unsavable with the reason`() = runTest {
        repository.entry = { Resource.Error("Data kalender tidak ditemukan (E-420003)") }
        val vm = started(entryId = "gone")
        vm.setTitle("Judul")

        vm.save()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isReady)
        assertEquals("Data kalender tidak ditemukan (E-420003)", vm.uiState.value.loadError)
        assertTrue(repository.previews.isEmpty())
        assertTrue(repository.creates.isEmpty())
        assertTrue(repository.updates.isEmpty())
    }
}
