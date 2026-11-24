package com.android.feature.lms.ui.coursedetail

import com.android.core.common.Resource
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.courseDetail
import com.android.feature.lms.domain.usecase.GetCourseAssignmentsUseCase
import com.android.feature.lms.domain.usecase.GetCourseDetailUseCase
import com.android.feature.lms.domain.usecase.GetCourseMaterialsUseCase
import com.android.feature.lms.domain.usecase.GetCourseQuizzesUseCase
import com.android.feature.lms.domain.usecase.GetCourseTopicsUseCase
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The course hub, which is five independent reads pretending to be one screen.
 *
 * Both tabs render the same merged classwork, so all four lists load up front rather than per-tab —
 * and each one records that it `loaded`, error or not, so the `force = false` path never re-fetches
 * a list that already answered. `CourseDetailUiState`'s own derivations (the DRAFT-quiz filter, the
 * Ringkasan count) are pinned by `CourseDetailUiStateTest` and deliberately not repeated here.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CourseDetailViewModelTest {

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
    fun `opening the course fans out to all five reads, once each`() = runTest {
        val vm = viewModel()

        vm.load("course-1")
        advanceUntilIdle()

        assertEquals(
            listOf(
                "getCourseDetail",
                "getCourseTopics",
                "getCourseMaterials",
                "getCourseAssignments",
                "getCourseQuizzes",
            ).sorted(),
            repository.calls.sorted(),
        )
        assertEquals("course-1", vm.uiState.value.course?.id)
    }

    @Test
    fun `re-announcing the same course reads nothing again`() = runTest {
        val vm = viewModel()

        vm.load("course-1")
        vm.load("course-1")
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "getCourseMaterials" })
    }

    @Test
    fun `a pull-to-refresh forces every list and the header`() = runTest {
        val vm = loaded()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(2, repository.calls.count { it == "getCourseDetail" })
        assertEquals(2, repository.calls.count { it == "getCourseTopics" })
        assertEquals(2, repository.calls.count { it == "getCourseMaterials" })
        assertEquals(2, repository.calls.count { it == "getCourseAssignments" })
        assertEquals(2, repository.calls.count { it == "getCourseQuizzes" })
    }

    /** The indicator has to survive until something actually arrives, not until the read starts. */
    @Test
    fun `the refresh indicator clears on the first answer, not on the first request`() = runTest {
        val vm = loaded()
        repository.inFlight = CompletableDeferred()

        vm.refresh()
        runCurrent()

        assertTrue("every list is still only at its Loading emission", vm.uiState.value.isRefreshing)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isRefreshing)
    }

    /** The header is the only read `retry` is selective about — there is no point re-asking for it. */
    @Test
    fun `retry leaves a header that already loaded alone and re-reads the lists`() = runTest {
        val vm = loaded()

        vm.retry()
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "getCourseDetail" })
        assertEquals(2, repository.calls.count { it == "getCourseMaterials" })
    }

    @Test
    fun `retry re-reads a header that never arrived`() = runTest {
        repository.courseDetailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.load("course-1")
        advanceUntilIdle()

        repository.courseDetailAnswer = { Resource.Success(courseDetail()) }
        vm.retry()
        advanceUntilIdle()

        assertEquals(2, repository.calls.count { it == "getCourseDetail" })
        assertEquals("course-1", vm.uiState.value.course?.id)
    }

    /**
     * A list that failed still counts as answered. Without that, the `force = false` path would keep
     * re-issuing the same failing read every time the screen recomposed its way back to `load`.
     */
    @Test
    fun `a list that failed is still marked as loaded, and says why`() = runTest {
        repository.materialsAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()

        vm.load("course-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.materials.loaded)
        assertEquals("Masalah koneksi internet", vm.uiState.value.materials.error)
        assertFalse(vm.uiState.value.materials.isLoading)
    }

    @Test
    fun `a header that failed leaves the lists to carry the screen`() = runTest {
        repository.courseDetailAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()

        vm.load("course-1")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoadingHeader)
        assertEquals(null, vm.uiState.value.course)
        assertEquals(listOf("material-1"), vm.uiState.value.materials.items.map { it.id })
    }

    @Test
    fun `the classwork tab is not ready until every list has answered once`() = runTest {
        repository.inFlight = CompletableDeferred()
        val vm = viewModel()
        vm.load("course-1")
        runCurrent()

        assertTrue(vm.uiState.value.isClassworkLoading)

        repository.inFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isClassworkLoading)
    }

    @Test
    fun `switching tabs is local and reads nothing`() = runTest {
        val vm = loaded()

        vm.selectTab(CourseTab.CLASSWORK)

        assertEquals(CourseTab.CLASSWORK, vm.uiState.value.selectedTab)
        assertEquals(5, repository.calls.size)
    }

    @Test
    fun `each row opens its own destination`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.openMaterial("material-1")
        vm.openAssignment("assignment-1")
        vm.openQuiz("quiz-1")
        vm.back()
        advanceUntilIdle()

        assertEquals(
            listOf(
                CourseDetailEffect.NavigateToMaterial("material-1"),
                CourseDetailEffect.NavigateToAssignment("assignment-1"),
                CourseDetailEffect.NavigateToQuiz("quiz-1"),
                CourseDetailEffect.NavigateBack,
            ),
            effects,
        )
    }

    // ---- harness ----

    @Test
    fun `refreshing the classwork rereads the lists without the header or the spinner`() = runTest {
        val vm = loaded()
        repository.calls.clear()

        vm.refreshClasswork()
        advanceUntilIdle()

        assertEquals(0, repository.calls.count { it == "getCourseDetail" })
        assertEquals(1, repository.calls.count { it == "getCourseTopics" })
        assertEquals(1, repository.calls.count { it == "getCourseMaterials" })
        assertEquals(1, repository.calls.count { it == "getCourseAssignments" })
        assertEquals(1, repository.calls.count { it == "getCourseQuizzes" })
        assertFalse(vm.uiState.value.isRefreshing)
    }

    private fun viewModel() = CourseDetailViewModel(
        GetCourseDetailUseCase(repository),
        GetCourseMaterialsUseCase(repository),
        GetCourseAssignmentsUseCase(repository),
        GetCourseTopicsUseCase(repository),
        GetCourseQuizzesUseCase(repository),
    )

    private fun TestScope.loaded(): CourseDetailViewModel = viewModel().also {
        it.load("course-1")
        advanceUntilIdle()
    }
}
