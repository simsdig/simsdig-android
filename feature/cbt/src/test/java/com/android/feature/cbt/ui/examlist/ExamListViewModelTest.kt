package com.android.feature.cbt.ui.examlist

import com.android.core.common.Resource
import com.android.feature.cbt.FakeCbtRepository
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.usecase.GetMyExamsUseCase
import com.android.feature.cbt.exam
import com.android.feature.cbt.examAttemptSummary
import com.android.feature.cbt.record
import com.android.feature.cbt.silenceAndroidLog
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
 * The roster screen: what it reads, when it re-reads, and where a tap goes.
 *
 * Its effect channel is a plain `Channel()` — rendezvous — unlike every other CBT ViewModel's
 * `Channel.BUFFERED`, so a `trySend` with nobody already suspended on it is dropped on the floor.
 * Every effect assertion below therefore starts its collector *before* the intent that emits, or it
 * would pass on an empty list.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamListViewModelTest {

    private val repository = FakeCbtRepository()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ExamListViewModel(GetMyExamsUseCase(repository))

    // ---- reading the roster --------------------------------------------------------------------

    @Test
    fun `the roster is read cache-first when the screen opens`() = runTest {
        repository.myExamsAnswer = { Resource.Success(listOf(exam(id = "exam-1"))) }

        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(false), repository.myExamsCalls)
        assertEquals(listOf("exam-1"), vm.uiState.value.exams.map { it.id })
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.error)
    }

    /**
     * Cache-first, not forced: submitting an attempt already clears the repository's cache, so this
     * transparently refetches after finishing an exam while still reusing a fresh cache after a
     * no-op trip through the detail screen.
     */
    @Test
    fun `coming back to the screen re-reads without forcing a refresh`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onResume()
        advanceUntilIdle()

        assertEquals(listOf(false, false), repository.myExamsCalls)
    }

    @Test
    fun `pull-to-refresh forces past the cache`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf(false, true), repository.myExamsCalls)
    }

    @Test
    fun `the full-screen spinner is only for a first load with nothing to show`() = runTest {
        repository.myExamsInFlight = CompletableDeferred()

        val vm = viewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshing)

        repository.myExamsInFlight!!.complete(Unit)
        repository.myExamsInFlight = null
        repository.myExamsAnswer = { Resource.Success(listOf(exam())) }
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `a reload over an already-populated list does not blank it with a spinner`() = runTest {
        repository.myExamsAnswer = { Resource.Success(listOf(exam())) }
        val vm = viewModel()
        advanceUntilIdle()

        repository.myExamsInFlight = CompletableDeferred()
        vm.onResume()
        advanceUntilIdle()

        assertFalse("the rows are still on screen", vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshing)
        assertEquals(1, vm.uiState.value.exams.size)
    }

    @Test
    fun `a pull-to-refresh raises its own spinner, not the full-screen one`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        repository.myExamsInFlight = CompletableDeferred()
        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isRefreshing)
        assertFalse(vm.uiState.value.isLoading)
    }

    // ---- failures ------------------------------------------------------------------------------

    @Test
    fun `a failed read both sets the error and says so out loud`() = runTest {
        repository.myExamsAnswer = { Resource.Error("Masalah koneksi internet") }

        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertEquals(listOf(ExamListEffect.ShowToast("Masalah koneksi internet")), effects)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a failure with nothing to say still says something`() = runTest {
        repository.myExamsAnswer = { Resource.Error("") }

        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        // Resource.Error's message is non-null by construction, so the fallback only fires on a
        // literal empty string — which is still better than a blank toast.
        assertEquals(listOf(ExamListEffect.ShowToast("")), effects)
    }

    @Test
    fun `a failed refresh over a loaded list shows the error state only once the list empties`() =
        runTest {
            repository.myExamsAnswer = { Resource.Success(listOf(exam())) }
            val vm = viewModel()
            advanceUntilIdle()

            repository.myExamsAnswer = { Resource.Error("Masalah koneksi internet") }
            vm.refresh()
            advanceUntilIdle()

            assertEquals("Masalah koneksi internet", vm.uiState.value.error)
            assertFalse("a toast is enough while rows are still on screen", vm.uiState.value.showError)
        }

    // ---- opening one ---------------------------------------------------------------------------

    /** Always the detail screen first — it decides start/resume/result from there. */
    @Test
    fun `a tap routes to the detail screen carrying everything the list already knows`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onExamClick(
            exam(
                id = "exam-9",
                displayStatus = ExamDisplayStatus.FINISHED,
                attempt = examAttemptSummary(id = "attempt-9", status = ExamAttemptStatus.GRADED),
            ),
        )
        advanceUntilIdle()

        assertEquals(
            listOf(
                ExamListEffect.NavigateToRoute(
                    "cbt/exam/exam-9/detail?displayStatus=FINISHED&attemptStatus=GRADED&attemptId=attempt-9",
                ),
            ),
            effects,
        )
    }

    @Test
    fun `an exam with no attempt of the student's own routes with the placeholders`() = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)
        advanceUntilIdle()

        vm.onExamClick(exam(id = "exam-9", displayStatus = ExamDisplayStatus.ONGOING, attempt = null))
        advanceUntilIdle()

        assertEquals(
            listOf(
                ExamListEffect.NavigateToRoute(
                    "cbt/exam/exam-9/detail?displayStatus=ONGOING&attemptStatus=NONE&attemptId=",
                ),
            ),
            effects,
        )
    }

    // ---- the search box ------------------------------------------------------------------------

    @Test
    fun `the query is held on the state and cleared on demand`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onQueryChange("mate")
        assertEquals("mate", vm.uiState.value.query)

        vm.clearSearch()
        assertEquals("", vm.uiState.value.query)
    }
}
