package com.android.feature.lms.ui.courses

import com.android.core.common.Resource
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.course
import com.android.feature.lms.domain.usecase.GetCoursesUseCase
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The class list, which loads itself: there is no `load(id)` to call, so the first emission arrives
 * before anyone asks for anything.
 *
 * The two indicators are deliberately different states — the full-screen spinner is only for a first
 * load with nothing to show (`isLoading = !refresh && courses.isEmpty()`), so a pull-to-refresh over
 * a populated grid keeps the grid. Query and sort filtering is already pinned by `CoursesUiStateTest`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CoursesViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the list reads itself as soon as the screen exists`() = runTest {
        repository.coursesAnswer = { Resource.Success(listOf(course(id = "course-9"))) }

        val vm = CoursesViewModel(GetCoursesUseCase(repository))
        advanceUntilIdle()

        assertEquals(listOf("getCourses"), repository.calls)
        assertEquals(listOf("course-9"), vm.uiState.value.courses.map { it.id })
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `the first load with nothing to show puts the full-screen spinner up`() = runTest {
        repository.inFlight = CompletableDeferred()
        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshing)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
    }

    /** A refresh over a populated grid keeps the grid — the pull indicator carries it instead. */
    @Test
    fun `a refresh uses the pull indicator and never the full-screen spinner`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        repository.inFlight = CompletableDeferred()

        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isRefreshing)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals("the grid stays on screen while it reloads", 1, vm.uiState.value.courses.size)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isRefreshing)
        assertEquals(2, repository.calls.count { it == "getCourses" })
    }

    /** Both at once on purpose: the banner is what stays, the toast is what says it just happened. */
    @Test
    fun `a failed load both sets the error and announces it`() = runTest {
        repository.coursesAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshing)
        assertEquals(listOf(CoursesEffect.ShowToast("Masalah koneksi internet")), effects)
    }

    @Test
    fun `dismissing the error clears it without re-reading`() = runTest {
        repository.coursesAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()

        vm.clearError()

        assertNull(vm.uiState.value.error)
        assertEquals(1, repository.calls.count { it == "getCourses" })
    }

    @Test
    fun `a successful reload clears an error left over from the last one`() = runTest {
        repository.coursesAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()

        repository.coursesAnswer = { Resource.Success(listOf(course())) }
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(listOf("course-1"), vm.uiState.value.courses.map { it.id })
    }

    @Test
    fun `the search box and the sort button are local and read nothing`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onQueryChange("mate")
        vm.onSortChange(CourseSort.PROGRESS)

        assertEquals("mate", vm.uiState.value.query)
        assertEquals(CourseSort.PROGRESS, vm.uiState.value.sort)
        assertEquals(1, repository.calls.count { it == "getCourses" })
    }

    @Test
    fun `opening a class navigates by its id`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.openCourse("course-1")
        advanceUntilIdle()

        assertEquals(listOf(CoursesEffect.NavigateToCourse("course-1")), effects)
    }

    private fun viewModel() = CoursesViewModel(GetCoursesUseCase(repository))
}
