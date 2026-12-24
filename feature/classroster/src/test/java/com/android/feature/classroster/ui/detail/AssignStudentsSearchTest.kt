package com.android.feature.classroster.ui.detail

import com.android.core.common.Resource
import com.android.feature.classroster.FakeClassRosterRepository
import com.android.feature.classroster.availableStudent
import com.android.feature.classroster.data.remote.ClassRosterApiService
import com.android.feature.classroster.data.remote.dto.AvailableStudentDto
import com.android.feature.classroster.data.remote.dto.ClassDetailDto
import com.android.feature.classroster.data.remote.dto.ClassRosterListResponse
import com.android.feature.classroster.data.remote.dto.ClassRosterObjectResponse
import com.android.feature.classroster.data.repository.ClassRosterRepositoryImpl
import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.domain.repository.ClassRosterRepository
import com.android.feature.classroster.domain.usecase.AssignStudentsToClassUseCase
import com.android.feature.classroster.domain.usecase.GetAvailableStudentsUseCase
import com.android.feature.classroster.domain.usecase.GetClassDetailUseCase
import com.android.feature.classroster.domain.usecase.GetClassesUseCase
import com.android.feature.classroster.domain.usecase.MoveStudentsUseCase
import com.android.feature.classroster.domain.usecase.UnassignStudentsFromClassUseCase
import com.android.feature.classroster.record
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
import retrofit2.Response

/**
 * Tambah Siswa in a school with 120 students without a class. The server returns 50 of them at most,
 * so whoever comes later in the alphabet is only found when the typed name is sent (SG-772).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AssignStudentsSearchTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeClassRosterRepository().apply { availableStudentsAnswer = { Resource.Success(found(it)) } }

    private val school = (1..120).map { availableStudent(id(it), name = name(it), nisn = "0099%04d".format(it)) }

    /** Core's rule for `available-students`: the first 50 by name, matched on a part of the name and nothing else. */
    private fun found(search: String?): List<AvailableStudent> =
        school.filter { it.name.contains(search.orEmpty(), ignoreCase = true) }.take(50)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `every student is found by name, whatever the place in the list`() = runTest {
        val vm = sheetOpen()

        school.forEach { student ->
            search(vm, student.name)

            assertEquals(listOf(student.id), vm.shownIds())
        }
    }

    @Test
    fun `typing is one request per pause, for the text without the spaces around it`() = runTest {
        val vm = sheetOpen()

        listOf("S", "Si", "Siswa Uji 07", " Siswa Uji 077 ").forEach { vm.onAvailableStudentsQueryChange(it) }
        advanceUntilIdle()

        assertEquals(listOf(null, "Siswa Uji 077"), searches())
        assertEquals(listOf(id(77)), vm.shownIds())
    }

    @Test
    fun `one letter is searched too, and the loading ends`() = runTest {
        val vm = sheetOpen()

        search(vm, "x")

        assertEquals(listOf(null, "x"), searches())
        assertFalse(vm.uiState.value.availableStudentsLoading)
        assertEquals(emptyList<String>(), vm.shownIds())
    }

    @Test
    fun `an emptied field shows the first 50 again, and whoever is ticked`() = runTest {
        val vm = sheetOpen()
        search(vm, "Siswa Uji 11")
        vm.toggleAvailableStudentSelection(id(113))

        search(vm, "")

        assertEquals((1..50).map(::id) + id(113), vm.shownIds())
    }

    @Test
    fun `students ticked in several searches stay ticked and are added together`() = runTest {
        val vm = sheetOpen()
        listOf(3, 60, 120).forEach {
            search(vm, name(it))
            assertEquals(listOf(id(it)), vm.shownIds())
            vm.toggleAvailableStudentSelection(id(it))
        }
        search(vm, "Siswa Uji 08")
        assertEquals(setOf(id(3), id(60), id(120)), vm.uiState.value.selectedAvailableStudentIds)

        vm.confirmAssign()
        advanceUntilIdle()

        assertEquals(setOf(id(3), id(60), id(120)), repository.assignCalls.single().studentIds.toSet())
    }

    @Test
    fun `a student found twice is listed once`() = runTest {
        val vm = sheetOpen()

        search(vm, name(7))
        search(vm, "Siswa Uji 0")

        assertEquals(vm.shownIds().distinct(), vm.shownIds())
        assertEquals((1..50).map(::id), vm.shownIds())
    }

    @Test
    fun `an answer for an older text that arrives late changes nothing`() = runTest {
        // Through the real repository, which turns every exception into an error, a cancelled request included.
        val api = mockk<ClassRosterApiService>()
        coEvery { api.getClassDetail(any()) } returns
            Response.success(ClassRosterObjectResponse(result = ClassDetailDto(id = "class-1", name = "X IPA 1")))
        coEvery { api.getAvailableStudents(any(), any()) } coAnswers {
            val search = secondArg<String?>()
            delay(if (search == "Siswa") 5_000 else 10)
            Response.success(ClassRosterListResponse(result = found(search).map { it.toDto() }))
        }
        val vm = sheetOpen(ClassRosterRepositoryImpl(api))
        val effects = record(vm.effect)
        search(vm, "x")

        vm.onAvailableStudentsQueryChange("Siswa")
        advanceTimeBy(1_000)
        coVerify(exactly = 1) { api.getAvailableStudents(any(), "Siswa") }
        search(vm, name(120))
        advanceTimeBy(10_000)

        val state = vm.uiState.value
        assertEquals(listOf(id(120)), vm.shownIds())
        assertFalse("the full answer was the older one's", state.availableStudentsCutOff)
        assertFalse(state.availableStudentsLoading)
        assertNull("a search that was replaced has not failed", state.availableStudentsError)
        assertEquals(emptyList<ClassRosterDetailEffect>(), effects)
    }

    @Test
    fun `a failed search is a failure and not an empty result, and can be tried again`() = runTest {
        val vm = sheetOpen()
        vm.toggleAvailableStudentSelection(id(3))
        repository.availableStudentsAnswer = { Resource.Error("Masalah koneksi internet") }

        search(vm, name(120))

        val failed = vm.uiState.value
        assertEquals("Masalah koneksi internet", failed.availableStudentsError)
        assertFalse(failed.availableStudentsLoading)
        assertFalse("the hint is about an answer that is not there", failed.showAvailableStudentsHint)
        assertEquals(setOf(id(3)), failed.selectedAvailableStudentIds)
        assertTrue("the students already loaded stay", id(1) in failed.availableStudents.map { it.id })

        repository.availableStudentsAnswer = { Resource.Success(found(it)) }
        vm.retryAvailableStudents()
        assertNull(vm.uiState.value.availableStudentsError)
        advanceUntilIdle()

        assertEquals(listOf(null, name(120), name(120)), searches())
        assertEquals(listOf(id(120)), vm.shownIds())
    }

    @Test
    fun `typing after a failed search takes the failure away`() = runTest {
        val vm = sheetOpen()
        repository.availableStudentsAnswer = { Resource.Error("Terjadi kesalahan server") }
        search(vm, name(120))
        repository.availableStudentsAnswer = { Resource.Success(found(it)) }

        search(vm, name(119))

        assertNull(vm.uiState.value.availableStudentsError)
        assertEquals(listOf(id(119)), vm.shownIds())
    }

    @Test
    fun `nobody is said to be missing before the search has been answered`() = runTest {
        repository.availableStudentsAnswer = { delay(500); Resource.Success(found(it)) }
        val vm = sheetOpen()

        vm.onAvailableStudentsQueryChange(name(120))
        val seen = record(vm.uiState)
        advanceUntilIdle()

        assertTrue(seen.first().visibleAvailableStudents.isEmpty())
        assertTrue(seen.filter { it.visibleAvailableStudents.isEmpty() }.all { it.availableStudentsLoading })
        assertEquals(listOf(id(120)), vm.shownIds())
    }

    @Test
    fun `the hint shows with a full answer of 50 students, and not with 49`() = runTest {
        val vm = sheetOpen()
        assertTrue(vm.uiState.value.showAvailableStudentsHint)

        search(vm, name(120))
        assertFalse(vm.uiState.value.showAvailableStudentsHint)

        repository.availableStudentsAnswer = { Resource.Success(school.take(49)) }
        search(vm, "")
        assertEquals(49, vm.shownIds().size)
        assertFalse(vm.uiState.value.showAvailableStudentsHint)
    }

    @Test
    fun `while a search runs over students already shown, the sheet says so and the old hint is gone`() = runTest {
        val vm = sheetOpen()
        search(vm, name(120))
        assertFalse(vm.uiState.value.showSearchingMoreStudents)

        vm.onAvailableStudentsQueryChange("Siswa Uji 1")
        assertEquals("only what was loaded before", listOf(id(120)), vm.shownIds())
        assertTrue(vm.uiState.value.showSearchingMoreStudents)
        advanceUntilIdle()
        assertEquals((100..120).map(::id), vm.shownIds())
        assertFalse(vm.uiState.value.showSearchingMoreStudents)

        search(vm, "")
        assertTrue(vm.uiState.value.showAvailableStudentsHint)
        vm.onAvailableStudentsQueryChange("Siswa Uji 04")
        assertEquals((40..49).map(::id), vm.shownIds())
        assertFalse("the full answer was for the text before", vm.uiState.value.showAvailableStudentsHint)
    }

    @Test
    fun `whoever a complete answer no longer has is not offered, unless ticked`() = runTest {
        val vm = sheetOpen()
        search(vm, "Siswa Uji 11")
        vm.toggleAvailableStudentSelection(id(113))
        // Somebody else adds these two to another class.
        repository.availableStudentsAnswer = { search ->
            Resource.Success(found(search).filterNot { it.id == id(113) || it.id == id(114) })
        }

        search(vm, "Siswa Uji 1")

        assertEquals((100..120).map(::id) - id(114), vm.shownIds())
        assertEquals(setOf(id(113)), vm.uiState.value.selectedAvailableStudentIds)
    }

    @Test
    fun `a loaded student is still found by NISN, which the server answers with nobody`() = runTest {
        val vm = sheetOpen()

        search(vm, school[6].nisn)

        assertEquals(listOf(null, school[6].nisn), searches())
        assertEquals(listOf(id(7)), vm.shownIds())
    }

    @Test
    fun `a space around the same text asks nothing new`() = runTest {
        val vm = sheetOpen()
        search(vm, name(120))

        search(vm, name(120) + " ")

        assertEquals(listOf(null, name(120)), searches())
        assertFalse(vm.uiState.value.availableStudentsLoading)
        assertEquals(name(120) + " ", vm.uiState.value.availableStudentsQuery)
    }

    @Test
    fun `closing the sheet stops a search that was not sent yet`() = runTest {
        val vm = sheetOpen()

        vm.onAvailableStudentsQueryChange(name(120))
        vm.dismissAssignSheet()
        advanceUntilIdle()

        assertEquals(listOf(null), searches())
    }

    @Test
    fun `a sheet opened again does not offer the students that were just added`() = runTest {
        val vm = sheetOpen()
        vm.toggleAvailableStudentSelection(id(1))
        vm.confirmAssign()
        advanceUntilIdle()
        repository.availableStudentsAnswer = { delay(500); Resource.Success(found(it) - school.first()) }

        vm.openAssignSheet()
        advanceTimeBy(100)

        assertEquals(emptyList<String>(), vm.shownIds())
        assertTrue(vm.uiState.value.availableStudentsLoading)
        advanceUntilIdle()
        assertFalse(id(1) in vm.shownIds())
    }

    // ---- helpers ----

    private fun AvailableStudent.toDto() = AvailableStudentDto(id = id, name = name, nisn = nisn, nipd = nipd)

    private fun id(number: Int) = "s%03d".format(number)

    private fun name(number: Int) = "Siswa Uji %03d".format(number)

    private fun searches() = repository.availableStudentsCalls.map { it.search }

    private fun ClassRosterDetailViewModel.shownIds() = uiState.value.visibleAvailableStudents.map { it.id }

    private fun TestScope.search(vm: ClassRosterDetailViewModel, text: String) {
        vm.onAvailableStudentsQueryChange(text)
        advanceUntilIdle()
    }

    private fun TestScope.sheetOpen(repository: ClassRosterRepository = this@AssignStudentsSearchTest.repository) =
        ClassRosterDetailViewModel(
            getClassDetail = GetClassDetailUseCase(repository),
            getAvailableStudents = GetAvailableStudentsUseCase(repository),
            getClasses = GetClassesUseCase(repository),
            assignStudentsToClass = AssignStudentsToClassUseCase(repository),
            moveStudents = MoveStudentsUseCase(repository),
            unassignStudentsFromClass = UnassignStudentsFromClassUseCase(repository),
        ).also {
            it.load("class-1")
            it.openAssignSheet()
            advanceUntilIdle()
        }
}
