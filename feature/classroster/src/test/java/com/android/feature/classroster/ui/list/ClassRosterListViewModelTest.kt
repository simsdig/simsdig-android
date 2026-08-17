package com.android.feature.classroster.ui.list

import com.android.core.common.Resource
import com.android.feature.classroster.FakeClassRosterRepository
import com.android.feature.classroster.record
import com.android.feature.classroster.schoolClass
import com.android.feature.classroster.domain.usecase.GetClassAcademicYearsUseCase
import com.android.feature.classroster.domain.usecase.GetClassesUseCase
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

@OptIn(ExperimentalCoroutinesApi::class)
class ClassRosterListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeClassRosterRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ClassRosterListViewModel(
        getClasses = GetClassesUseCase(repository),
        getAcademicYears = GetClassAcademicYearsUseCase(repository),
    )

    // ---- start ----

    @Test
    fun `the screen opens on an unfiltered list and the years that can filter it`() = runTest {
        repository.classesAnswer = { Resource.Success(listOf(schoolClass("class-1"))) }
        repository.academicYearsAnswer = { Resource.Success(listOf("2026/2027", "2025/2026")) }

        val vm = started()

        assertEquals(FakeClassRosterRepository.ClassesCall(null, null, null), repository.classesCalls.single())
        assertEquals(1, repository.academicYearsCalls)
        assertEquals(listOf("class-1"), vm.uiState.value.classes.map { it.id })
        assertEquals(listOf("2026/2027", "2025/2026"), vm.uiState.value.academicYears)
        assertFalse(vm.uiState.value.loading)
    }

    /**
     * The year filter is a convenience on top of the list, not a precondition for it. A refused or
     * broken years read must not leave the screen with nothing on it.
     */
    @Test
    fun `a failed year read still leaves the class list on screen`() = runTest {
        repository.classesAnswer = { Resource.Success(listOf(schoolClass("class-1"))) }
        repository.academicYearsAnswer = { Resource.Error("Terjadi kesalahan server") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertEquals(listOf("class-1"), vm.uiState.value.classes.map { it.id })
        assertEquals(emptyList<String>(), vm.uiState.value.academicYears)
        assertNull(vm.uiState.value.error)
        assertEquals("a missing filter is not worth a toast over the list that did load", emptyList<Any>(), effects)
    }

    @Test
    fun `no classes at all is an empty state, not an error`() = runTest {
        val vm = started()

        assertTrue(vm.uiState.value.isEmpty)
        assertFalse(vm.uiState.value.showError)
    }

    // ---- search ----

    @Test
    fun `a query shorter than the server's minimum is held back entirely`() = runTest {
        val vm = started()

        vm.onQueryChange("XI")
        advanceUntilIdle()

        assertEquals("1-2 characters are a 400 server-side, never an unfiltered list", 1, repository.classesCalls.size)
        assertEquals("XI", vm.uiState.value.query)
    }

    @Test
    fun `a real query is debounced into a single request`() = runTest {
        val vm = started()

        vm.onQueryChange("XI ")
        vm.onQueryChange("XI I")
        vm.onQueryChange("XI IPA")
        advanceUntilIdle()

        assertEquals("one request per pause, not one per keystroke", 2, repository.classesCalls.size)
        assertEquals("XI IPA", repository.classesCalls.last().search)
    }

    @Test
    fun `clearing the query drops the search filter without waiting`() = runTest {
        val vm = started()
        vm.onQueryChange("XI IPA")
        advanceUntilIdle()

        vm.onQueryChange("")
        advanceUntilIdle()

        assertNull(repository.classesCalls.last().search)
        assertEquals("", vm.uiState.value.query)
    }

    // ---- year filter ----

    @Test
    fun `choosing a year refetches with it and choosing Semua tahun drops it again`() = runTest {
        val vm = started()

        vm.onAcademicYearChange("2025/2026")
        advanceUntilIdle()

        assertEquals("2025/2026", vm.uiState.value.selectedAcademicYear)
        assertEquals("2025/2026", repository.classesCalls.last().academicYear)

        vm.onAcademicYearChange(null)
        advanceUntilIdle()

        assertNull(vm.uiState.value.selectedAcademicYear)
        assertNull(repository.classesCalls.last().academicYear)
    }

    @Test
    fun `the year filter is sent together with the query already typed`() = runTest {
        val vm = started()
        vm.onQueryChange("XI IPA")
        advanceUntilIdle()

        vm.onAcademicYearChange("2025/2026")
        advanceUntilIdle()

        val call = repository.classesCalls.last()
        assertEquals("XI IPA", call.search)
        assertEquals("2025/2026", call.academicYear)
    }

    // ---- refresh & retry ----

    @Test
    fun `refresh and retry both reload the list`() = runTest {
        repository.classesAnswer = { Resource.Success(listOf(schoolClass("class-1"))) }
        val vm = started()

        vm.refresh()
        advanceUntilIdle()
        assertEquals(2, repository.classesCalls.size)
        assertFalse(vm.uiState.value.refreshing)

        vm.retry()
        advanceUntilIdle()
        assertEquals(3, repository.classesCalls.size)
        assertFalse(vm.uiState.value.loading)
    }

    @Test
    fun `refresh keeps the list on screen instead of blanking it`() = runTest {
        repository.classesAnswer = { Resource.Success(listOf(schoolClass("class-1"))) }
        val vm = started()
        val states = record(vm.uiState)

        vm.refresh()
        advanceUntilIdle()

        assertTrue(
            "pull-to-refresh shows its own indicator; the full-screen spinner would hide the rows",
            states.any { it.refreshing && !it.loading && it.classes.isNotEmpty() },
        )
        assertFalse(states.last().refreshing)
    }

    // ---- failure ----

    @Test
    fun `a failed read becomes the error state and a toast`() = runTest {
        repository.classesAnswer = { Resource.Error("Anda tidak memiliki akses (E-100005)") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertEquals("Anda tidak memiliki akses (E-100005)", vm.uiState.value.error)
        assertTrue(vm.uiState.value.showError)
        assertFalse(vm.uiState.value.loading)
        assertEquals(
            listOf(ClassRosterListEffect.ShowToast("Anda tidak memiliki akses (E-100005)")),
            effects,
        )
    }

    @Test
    fun `a successful retry clears the error left by the failed read`() = runTest {
        repository.classesAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = started()
        repository.classesAnswer = { Resource.Success(listOf(schoolClass("class-1"))) }

        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.showError)
        assertEquals(listOf("class-1"), vm.uiState.value.classes.map { it.id })
    }

    // ---- navigation ----

    @Test
    fun `opening a class carries its id to the detail screen`() = runTest {
        val vm = started()
        val effects = record(vm.effect)

        vm.openClass(schoolClass("class-7"))
        advanceUntilIdle()

        assertEquals(listOf(ClassRosterListEffect.NavigateToDetail("class-7")), effects)
    }

    // ---- helpers ----

    private fun TestScope.started(): ClassRosterListViewModel {
        val vm = viewModel()
        advanceUntilIdle()
        return vm
    }
}
