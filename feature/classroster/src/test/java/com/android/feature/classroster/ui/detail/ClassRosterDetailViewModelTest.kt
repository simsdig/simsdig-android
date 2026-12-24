package com.android.feature.classroster.ui.detail

import com.android.core.common.Resource
import com.android.feature.classroster.FakeClassRosterRepository
import com.android.feature.classroster.availableStudent
import com.android.feature.classroster.classDetail
import com.android.feature.classroster.record
import com.android.feature.classroster.rosterStudent
import com.android.feature.classroster.schoolClass
import com.android.feature.classroster.domain.model.UnassignStudentStatus
import com.android.feature.classroster.domain.usecase.AssignStudentsToClassUseCase
import com.android.feature.classroster.domain.usecase.GetAvailableStudentsUseCase
import com.android.feature.classroster.domain.usecase.GetClassDetailUseCase
import com.android.feature.classroster.domain.usecase.GetClassesUseCase
import com.android.feature.classroster.domain.usecase.MoveStudentsUseCase
import com.android.feature.classroster.domain.usecase.UnassignStudentsFromClassUseCase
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

/**
 * The roster screen holds two independent multi-selections at once — the students already in the
 * class, and the available students inside the assign sheet — plus a move target and a dialog, and
 * all three confirms act on one of them. Most of what is asserted here is that one selection never
 * leaks into another action.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ClassRosterDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeClassRosterRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ClassRosterDetailViewModel(
        getClassDetail = GetClassDetailUseCase(repository),
        getAvailableStudents = GetAvailableStudentsUseCase(repository),
        getClasses = GetClassesUseCase(repository),
        assignStudentsToClass = AssignStudentsToClassUseCase(repository),
        moveStudents = MoveStudentsUseCase(repository),
        unassignStudentsFromClass = UnassignStudentsFromClassUseCase(repository),
    )

    // ---- load, refresh, retry ----

    @Test
    fun `load reads the class it was handed`() = runTest {
        repository.detailAnswer = {
            Resource.Success(classDetail(id = CLASS_ID, students = listOf(rosterStudent("s1"))))
        }
        val vm = loaded()

        assertEquals(listOf(CLASS_ID), repository.detailCalls)
        assertEquals(listOf("s1"), vm.uiState.value.students.map { it.id })
        assertFalse(vm.uiState.value.loading)
        assertNull(vm.uiState.value.error)
    }

    /** The screen calls `load` from a `LaunchedEffect`, which re-runs on every recomposition. */
    @Test
    fun `load is idempotent`() = runTest {
        val vm = loaded()

        vm.load(CLASS_ID)
        advanceUntilIdle()

        assertEquals(1, repository.detailCalls.size)
    }

    @Test
    fun `an empty roster is an empty state, not an error`() = runTest {
        repository.detailAnswer = { Resource.Success(classDetail(students = emptyList())) }
        val vm = loaded()

        assertTrue(vm.uiState.value.isEmpty)
        assertFalse(vm.uiState.value.showError)
    }

    @Test
    fun `a failed load becomes the error state and a toast`() = runTest {
        repository.detailAnswer = { Resource.Error("Anda tidak memiliki akses (E-100005)") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.load(CLASS_ID)
        advanceUntilIdle()

        assertEquals("Anda tidak memiliki akses (E-100005)", vm.uiState.value.error)
        assertTrue(vm.uiState.value.showError)
        assertEquals(
            listOf("Anda tidak memiliki akses (E-100005)"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
    }

    @Test
    fun `retry after a failure reads the class again`() = runTest {
        repository.detailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = loaded()
        repository.detailAnswer = { Resource.Success(classDetail(students = listOf(rosterStudent("s1")))) }

        vm.retry()
        advanceUntilIdle()

        assertEquals(2, repository.detailCalls.size)
        assertNull(vm.uiState.value.error)
        assertEquals(listOf("s1"), vm.uiState.value.students.map { it.id })
    }

    @Test
    fun `refresh keeps the roster on screen instead of blanking it`() = runTest {
        repository.detailAnswer = { Resource.Success(classDetail(students = listOf(rosterStudent("s1")))) }
        val vm = loaded()
        val states = record(vm.uiState)

        vm.refresh()
        advanceUntilIdle()

        assertTrue(
            "pull-to-refresh shows its own indicator; the full-screen spinner would hide the rows",
            states.any { it.refreshing && !it.loading && it.classDetail != null },
        )
        assertFalse(states.last().refreshing)
    }

    // ---- roster selection ----

    @Test
    fun `tapping a student twice selects then deselects it`() = runTest {
        val vm = loaded()

        vm.toggleStudentSelection("s1")
        vm.toggleStudentSelection("s2")
        assertEquals(setOf("s1", "s2"), vm.uiState.value.selectedStudentIds)
        assertTrue(vm.uiState.value.hasSelection)

        vm.toggleStudentSelection("s1")
        assertEquals(setOf("s2"), vm.uiState.value.selectedStudentIds)
    }

    @Test
    fun `clearSelection empties the roster selection`() = runTest {
        val vm = loaded()
        vm.toggleStudentSelection("s1")

        vm.clearSelection()

        assertEquals(emptySet<String>(), vm.uiState.value.selectedStudentIds)
        assertFalse(vm.uiState.value.hasSelection)
    }

    /** A refresh only re-reads the roster; the admin's in-progress selection is theirs to drop. */
    @Test
    fun `a refresh leaves the selection standing`() = runTest {
        val vm = loaded()
        vm.toggleStudentSelection("s1")

        vm.refresh()
        advanceUntilIdle()

        assertEquals(setOf("s1"), vm.uiState.value.selectedStudentIds)
    }

    // ---- assign sheet ----

    @Test
    fun `opening the assign sheet fetches the whole unfiltered list once`() = runTest {
        repository.availableStudentsAnswer = { Resource.Success(listOf(availableStudent("a1"))) }
        val vm = loaded()

        vm.openAssignSheet()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showAssignSheet)
        assertEquals(
            FakeClassRosterRepository.AvailableStudentsCall(CLASS_ID, null),
            repository.availableStudentsCalls.single(),
        )
        assertEquals(listOf("a1"), vm.uiState.value.availableStudents.map { it.id })
        assertFalse(vm.uiState.value.availableStudentsLoading)
    }

    /**
     * The server's own `search` on this route matches names only, so a NISN or NIPD is matched among
     * the students already fetched, and at once. What is typed is sent as well: [AssignStudentsSearchTest].
     */
    @Test
    fun `typing in the assign sheet filters the fetched students at once across name, NISN and NIPD`() = runTest {
        repository.availableStudentsAnswer = {
            Resource.Success(
                listOf(
                    availableStudent("a1", name = "Budi Santoso", nisn = "0051111111", nipd = "1201"),
                    availableStudent("a2", name = "Citra Dewi", nisn = "0052222222", nipd = "1202"),
                ),
            )
        }
        val vm = loaded()
        vm.openAssignSheet()
        advanceUntilIdle()

        vm.onAvailableStudentsQueryChange("budi")
        assertEquals(listOf("a1"), vm.uiState.value.visibleAvailableStudents.map { it.id })

        vm.onAvailableStudentsQueryChange("0052222222")
        assertEquals(listOf("a2"), vm.uiState.value.visibleAvailableStudents.map { it.id })

        vm.onAvailableStudentsQueryChange("1201")
        assertEquals(listOf("a1"), vm.uiState.value.visibleAvailableStudents.map { it.id })

        vm.onAvailableStudentsQueryChange("   ")
        assertEquals(listOf("a1", "a2"), vm.uiState.value.visibleAvailableStudents.map { it.id })

        advanceUntilIdle()
        assertEquals(
            "a text that was replaced before the pause is never sent, and the emptied field reads the list again",
            listOf(null, null),
            repository.availableStudentsCalls.map { it.search },
        )
    }

    @Test
    fun `a failed available-students read is reported without closing the sheet`() = runTest {
        repository.availableStudentsAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.openAssignSheet()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showAssignSheet)
        assertFalse(vm.uiState.value.availableStudentsLoading)
        assertEquals(
            listOf("Masalah koneksi internet"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
    }

    @Test
    fun `confirmAssign with nothing ticked never reaches the server`() = runTest {
        val vm = loaded()
        vm.openAssignSheet()
        advanceUntilIdle()

        vm.confirmAssign()
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), repository.assignCalls)
    }

    @Test
    fun `confirmAssign sends the ticked students, closes the sheet and re-reads the roster`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        vm.openAssignSheet()
        advanceUntilIdle()
        vm.toggleAvailableStudentSelection("a1")
        vm.toggleAvailableStudentSelection("a2")

        vm.confirmAssign()
        advanceUntilIdle()

        assertEquals(CLASS_ID, repository.assignCalls.single().classId)
        assertEquals(setOf("a1", "a2"), repository.assignCalls.single().studentIds.toSet())
        assertFalse(vm.uiState.value.showAssignSheet)
        assertFalse(vm.uiState.value.assigning)
        assertEquals(
            listOf("2 siswa ditambahkan ke kelas"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
        assertEquals("the roster must be re-read so the new rows appear", 2, repository.detailCalls.size)
    }

    @Test
    fun `a rejected assign leaves the sheet open with the ticks intact`() = runTest {
        repository.assignAnswer = { Resource.Error("Siswa sudah terdaftar di kelas ini (E-150004)") }
        val vm = loaded()
        val effects = record(vm.effect)
        vm.openAssignSheet()
        advanceUntilIdle()
        vm.toggleAvailableStudentSelection("a1")

        vm.confirmAssign()
        advanceUntilIdle()

        assertTrue("a refusal is correctable; closing the sheet would throw the work away", vm.uiState.value.showAssignSheet)
        assertFalse(vm.uiState.value.assigning)
        assertEquals(setOf("a1"), vm.uiState.value.selectedAvailableStudentIds)
        assertEquals(
            listOf("Siswa sudah terdaftar di kelas ini (E-150004)"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
        assertEquals("a failed assign changes nothing, so there is nothing to re-read", 1, repository.detailCalls.size)
    }

    /**
     * The sheet's own selection is wiped by [ClassRosterDetailViewModel.openAssignSheet], not by the
     * dismiss — what matters to the admin is that a reopened sheet starts blank either way.
     */
    @Test
    fun `a reopened assign sheet does not start pre-ticked`() = runTest {
        val vm = loaded()
        vm.openAssignSheet()
        advanceUntilIdle()
        vm.toggleAvailableStudentSelection("a1")
        vm.onAvailableStudentsQueryChange("budi")

        vm.dismissAssignSheet()
        assertFalse(vm.uiState.value.showAssignSheet)

        vm.openAssignSheet()
        advanceUntilIdle()

        assertEquals(emptySet<String>(), vm.uiState.value.selectedAvailableStudentIds)
        assertEquals("", vm.uiState.value.availableStudentsQuery)
    }

    /** Ticking a name in the assign sheet must not arm the move/unassign actions behind it. */
    @Test
    fun `the sheet selection is independent of the roster selection`() = runTest {
        val vm = loaded()
        vm.openAssignSheet()
        advanceUntilIdle()

        vm.toggleAvailableStudentSelection("a1")

        assertEquals(emptySet<String>(), vm.uiState.value.selectedStudentIds)
        assertFalse(vm.uiState.value.hasSelection)
    }

    // ---- move sheet ----

    @Test
    fun `the move sheet cannot be opened with nothing selected`() = runTest {
        val vm = loaded()

        vm.openMoveSheet()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showMoveSheet)
        assertEquals(emptyList<Any>(), repository.classesCalls)
    }

    @Test
    fun `opening the move sheet lists every class except the one being viewed`() = runTest {
        repository.classesAnswer = {
            Resource.Success(listOf(schoolClass(CLASS_ID), schoolClass("class-2"), schoolClass("class-3")))
        }
        val vm = loaded()
        vm.toggleStudentSelection("s1")

        vm.openMoveSheet()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showMoveSheet)
        assertEquals(
            "moving a student into the class they are already in is not a move",
            listOf("class-2", "class-3"),
            vm.uiState.value.moveTargetClasses.map { it.id },
        )
        assertEquals(FakeClassRosterRepository.ClassesCall(null, null, null), repository.classesCalls.single())
        assertFalse(vm.uiState.value.moveTargetClassesLoading)
    }

    @Test
    fun `a target query shorter than the server's minimum is held back`() = runTest {
        val vm = moveSheetOpen()

        vm.onMoveTargetQueryChange("XI")
        advanceUntilIdle()

        assertEquals("1-2 characters are a 400 server-side", 1, repository.classesCalls.size)
        assertEquals("XI", vm.uiState.value.moveTargetQuery)
    }

    @Test
    fun `a real target query is debounced into a single request`() = runTest {
        val vm = moveSheetOpen()

        vm.onMoveTargetQueryChange("XI ")
        vm.onMoveTargetQueryChange("XI I")
        vm.onMoveTargetQueryChange("XI IPA")
        advanceUntilIdle()

        assertEquals("one request per pause, not one per keystroke", 2, repository.classesCalls.size)
        assertEquals("XI IPA", repository.classesCalls.last().search)
    }

    @Test
    fun `clearing the target query drops the filter without waiting`() = runTest {
        val vm = moveSheetOpen()
        vm.onMoveTargetQueryChange("XI IPA")
        advanceUntilIdle()

        vm.onMoveTargetQueryChange("")
        advanceUntilIdle()

        assertNull(repository.classesCalls.last().search)
    }

    @Test
    fun `a failed target read is reported without closing the sheet`() = runTest {
        repository.classesAnswer = { Resource.Error("Terjadi kesalahan server") }
        val vm = loaded()
        val effects = record(vm.effect)
        vm.toggleStudentSelection("s1")

        vm.openMoveSheet()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showMoveSheet)
        assertFalse(vm.uiState.value.moveTargetClassesLoading)
        assertEquals(
            listOf("Terjadi kesalahan server"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
    }

    @Test
    fun `confirmMove without a target never reaches the server`() = runTest {
        val vm = moveSheetOpen()

        vm.confirmMove()
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), repository.moveCalls)
    }

    @Test
    fun `confirmMove sends the roster selection to the chosen class and then clears it`() = runTest {
        val vm = loaded()
        vm.toggleStudentSelection("s1")
        vm.toggleStudentSelection("s2")
        vm.openMoveSheet()
        advanceUntilIdle()
        vm.selectMoveTarget("class-2")

        vm.confirmMove()
        advanceUntilIdle()

        val call = repository.moveCalls.single()
        assertEquals(CLASS_ID, call.classId)
        assertEquals("class-2", call.targetClassId)
        assertEquals(setOf("s1", "s2"), call.studentIds.toSet())
        assertFalse(vm.uiState.value.showMoveSheet)
        assertFalse(vm.uiState.value.moving)
        assertEquals(
            "the moved students are no longer in this roster, so keeping them ticked would arm the next action on rows that are gone",
            emptySet<String>(),
            vm.uiState.value.selectedStudentIds,
        )
        assertEquals(2, repository.detailCalls.size)
    }

    /**
     * The server decides how many students it actually moved — a row already moved by another admin
     * is not counted. Reporting the size of the local selection instead would quietly overstate it.
     */
    @Test
    fun `the count the server returned is what the admin is told`() = runTest {
        repository.moveAnswer = { Resource.Success(2) }
        val vm = loaded()
        val effects = record(vm.effect)
        vm.toggleStudentSelection("s1")
        vm.toggleStudentSelection("s2")
        vm.toggleStudentSelection("s3")
        vm.openMoveSheet()
        advanceUntilIdle()
        vm.selectMoveTarget("class-2")

        vm.confirmMove()
        advanceUntilIdle()

        assertEquals(
            listOf("2 siswa dipindahkan"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
    }

    @Test
    fun `a rejected move leaves the sheet open and the selection standing`() = runTest {
        repository.moveAnswer = { Resource.Error("targetClassId sama dengan kelas asal (E-150006)") }
        val vm = loaded()
        val effects = record(vm.effect)
        vm.toggleStudentSelection("s1")
        vm.openMoveSheet()
        advanceUntilIdle()
        vm.selectMoveTarget("class-2")

        vm.confirmMove()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showMoveSheet)
        assertFalse(vm.uiState.value.moving)
        assertEquals("nothing moved, so the rows are still there to retry on", setOf("s1"), vm.uiState.value.selectedStudentIds)
        assertEquals(
            listOf("targetClassId sama dengan kelas asal (E-150006)"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
        assertEquals(1, repository.detailCalls.size)
    }

    /**
     * The target is reset by [ClassRosterDetailViewModel.openMoveSheet] rather than by the dismiss.
     * The guarantee that matters is the same one: a reopened sheet has no class pre-chosen, so the
     * confirm cannot fire against a target picked in an abandoned attempt.
     */
    @Test
    fun `a reopened move sheet has no target pre-chosen`() = runTest {
        val vm = moveSheetOpen()
        vm.selectMoveTarget("class-2")
        vm.onMoveTargetQueryChange("XI IPA")
        advanceUntilIdle()

        vm.dismissMoveSheet()
        assertFalse(vm.uiState.value.showMoveSheet)

        vm.openMoveSheet()
        advanceUntilIdle()

        assertNull(vm.uiState.value.selectedTargetClassId)
        assertEquals("", vm.uiState.value.moveTargetQuery)
    }

    // ---- unassign dialog ----

    @Test
    fun `the unassign dialog cannot be opened with nothing selected`() = runTest {
        val vm = loaded()

        vm.openUnassignDialog()

        assertFalse(vm.uiState.value.showUnassignDialog)
    }

    @Test
    fun `confirmUnassign forwards the chosen status, clears the selection and re-reads the roster`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        vm.toggleStudentSelection("s1")
        vm.openUnassignDialog()
        vm.setUnassignStatus(UnassignStudentStatus.TRANSFERRED)

        vm.confirmUnassign()
        advanceUntilIdle()

        assertEquals(
            FakeClassRosterRepository.UnassignCall(CLASS_ID, listOf("s1"), UnassignStudentStatus.TRANSFERRED),
            repository.unassignCalls.single(),
        )
        assertFalse(vm.uiState.value.showUnassignDialog)
        assertFalse(vm.uiState.value.unassigning)
        assertEquals(emptySet<String>(), vm.uiState.value.selectedStudentIds)
        assertEquals(
            listOf("1 siswa dikeluarkan dari kelas"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
        assertEquals(2, repository.detailCalls.size)
    }

    /** No status means "leave the enrolment ACTIVE" — the field must be omitted, not guessed at. */
    @Test
    fun `an unassign with no status chosen sends none`() = runTest {
        val vm = loaded()
        vm.toggleStudentSelection("s1")
        vm.openUnassignDialog()

        vm.confirmUnassign()
        advanceUntilIdle()

        assertNull(repository.unassignCalls.single().studentStatus)
    }

    @Test
    fun `a rejected unassign leaves the dialog open and the selection standing`() = runTest {
        repository.unassignAnswer = { Resource.Error("Anda tidak memiliki akses (E-100005)") }
        val vm = loaded()
        val effects = record(vm.effect)
        vm.toggleStudentSelection("s1")
        vm.openUnassignDialog()

        vm.confirmUnassign()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showUnassignDialog)
        assertFalse(vm.uiState.value.unassigning)
        assertEquals(setOf("s1"), vm.uiState.value.selectedStudentIds)
        assertEquals(
            listOf("Anda tidak memiliki akses (E-100005)"),
            effects.map { (it as ClassRosterDetailEffect.ShowToast).message },
        )
        assertEquals(1, repository.detailCalls.size)
    }

    @Test
    fun `confirmUnassign with nothing selected never reaches the server`() = runTest {
        val vm = loaded()

        vm.confirmUnassign()
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), repository.unassignCalls)
    }

    /** A status picked in an abandoned attempt must not ride along into the next one. */
    @Test
    fun `a reopened unassign dialog starts with no status`() = runTest {
        val vm = loaded()
        vm.toggleStudentSelection("s1")
        vm.openUnassignDialog()
        vm.setUnassignStatus(UnassignStudentStatus.DROPPED_OUT)

        vm.dismissUnassignDialog()
        assertFalse(vm.uiState.value.showUnassignDialog)

        vm.openUnassignDialog()

        assertTrue(vm.uiState.value.showUnassignDialog)
        assertNull(vm.uiState.value.unassignStatus)
    }

    // ---- helpers ----

    private fun TestScope.loaded(classId: String = CLASS_ID): ClassRosterDetailViewModel {
        val vm = viewModel()
        vm.load(classId)
        advanceUntilIdle()
        return vm
    }

    private fun TestScope.moveSheetOpen(): ClassRosterDetailViewModel {
        val vm = loaded()
        vm.toggleStudentSelection("s1")
        vm.openMoveSheet()
        advanceUntilIdle()
        return vm
    }

    private companion object {
        const val CLASS_ID = "class-1"
    }
}
