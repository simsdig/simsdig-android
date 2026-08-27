package com.android.feature.cbt.ui.examresult

import com.android.core.common.Resource
import com.android.core.question.model.AnswerGrading
import com.android.feature.cbt.FakeCbtRepository
import com.android.feature.cbt.data.repository.CbtErrors
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.usecase.GetExamAttemptUseCase
import com.android.feature.cbt.domain.usecase.GetExamDetailUseCase
import com.android.feature.cbt.errorBody
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.examDetail
import com.android.feature.cbt.question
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
 * The result screen, whose whole job is deciding how much of a graded attempt the student may see.
 *
 * Three independent things have to line up before any per-question grading is shown: the attempt is
 * GRADED, the owner's `showResults` is on, and the attempt is not a lockout. They are fetched from
 * two different endpoints, so each of them can be the one that is missing — and every combination
 * that is not all three reads as "withheld" rather than as an empty screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamResultViewModelTest {

    private val repository = FakeCbtRepository()

    @Before
    fun setUp() {
        silenceAndroidLog()
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun started(locked: Boolean = false) = ExamResultViewModel(
        getExamAttempt = GetExamAttemptUseCase(repository),
        getExamDetail = GetExamDetailUseCase(repository),
    ).also { it.start("exam-1", "attempt-1", locked) }

    // ---- the three gates, on the state alone -----------------------------------------------------

    private fun state(
        status: ExamAttemptStatus? = ExamAttemptStatus.GRADED,
        showResults: Boolean = true,
        navLocked: Boolean = false,
    ) = ExamResultUiState(
        isLoading = false,
        status = status,
        navLocked = navLocked,
        showResults = showResults,
    )

    /** The nav arg only covers the gap before the fetch resolves; the loaded status is the truth. */
    @Test
    fun `the loaded status outranks the nav arg in both directions`() {
        assertFalse(
            "a nav arg that said locked is corrected by a GRADED attempt",
            state(status = ExamAttemptStatus.GRADED, navLocked = true).effectiveLocked,
        )
        assertTrue(state(status = ExamAttemptStatus.LOCKED, navLocked = false).effectiveLocked)
    }

    @Test
    fun `the nav arg stands in until the status has loaded`() {
        assertTrue(state(status = null, navLocked = true).effectiveLocked)
        assertFalse(state(status = null, navLocked = false).effectiveLocked)
    }

    @Test
    fun `grading needs GRADED and showResults and no lockout, all three`() {
        assertTrue(state().resultsVisible)
        assertFalse(state(showResults = false).resultsVisible)
        assertFalse(state(status = ExamAttemptStatus.SUBMITTED).resultsVisible)
        assertFalse(state(status = ExamAttemptStatus.LOCKED).resultsVisible)
        assertFalse(state(navLocked = true, status = null).resultsVisible)
    }

    @Test
    fun `a submitted attempt is waiting for grading, and only that`() {
        assertTrue(state(status = ExamAttemptStatus.SUBMITTED).isWaitingForGrading)
        assertFalse(state(status = ExamAttemptStatus.GRADED).isWaitingForGrading)
        assertFalse(state(status = ExamAttemptStatus.LOCKED).isWaitingForGrading)
        assertFalse("nothing is being waited on before the status loads", state(status = null).isWaitingForGrading)
    }

    /**
     * A stale `locked = true` nav arg cannot make a SUBMITTED attempt read as a lockout: the loaded
     * status wins in [ExamResultUiState.effectiveLocked], so the screen still says the work is with
     * the teacher rather than showing a lockout the server does not report.
     */
    @Test
    fun `a stale locked nav arg does not turn a submitted attempt into a lockout`() {
        val stale = state(status = ExamAttemptStatus.SUBMITTED, navLocked = true)

        assertFalse(stale.effectiveLocked)
        assertTrue(stale.isWaitingForGrading)
    }

    @Test
    fun `a graded attempt with results switched off says so, rather than showing nothing`() {
        assertTrue(state(showResults = false).isHiddenByTeacher)
        assertFalse(state(showResults = true).isHiddenByTeacher)
        assertFalse(state(status = ExamAttemptStatus.SUBMITTED, showResults = false).isHiddenByTeacher)
        assertFalse(state(status = ExamAttemptStatus.LOCKED, showResults = false).isHiddenByTeacher)
    }

    /** A question left unanswered still scores 0 on submit, so a missing entry is not "unknown". */
    @Test
    fun `a question with no grading entry defaults to wrong and zero points`() {
        val q = question(id = "q-1")
        val graded = ExamResultUiState(
            answerGrading = mapOf("q-2" to AnswerGrading(isCorrect = true, earnedPoints = 10, feedback = "Bagus")),
        )

        assertEquals(AnswerGrading(isCorrect = false, earnedPoints = 0, feedback = null), graded.gradingFor(q))
        assertEquals(
            AnswerGrading(isCorrect = true, earnedPoints = 10, feedback = "Bagus"),
            graded.gradingFor(question(id = "q-2")),
        )
    }

    // ---- loading -----------------------------------------------------------------------------------

    @Test
    fun `both fetches run once however many times the screen starts`() = runTest {
        val vm = started()
        vm.start("exam-1", "attempt-1", false)
        advanceUntilIdle()

        assertEquals(listOf("attempt-1"), repository.attemptCalls)
        assertEquals(listOf("exam-1"), repository.examDetailCalls)
    }

    @Test
    fun `a graded attempt arrives with its questions, answers, grading and score`() = runTest {
        repository.attemptAnswer = {
            Resource.Success(
                examAttemptDetail(
                    status = ExamAttemptStatus.GRADED,
                    questions = listOf(question(id = "q-1")),
                    answerGrading = mapOf("q-1" to AnswerGrading(true, 10, null)),
                    totalScore = 88,
                ),
            )
        }
        repository.examDetailAnswer = {
            Resource.Success(examDetail(showResults = true, showPoints = true, passingScore = 75))
        }

        val vm = started()
        advanceUntilIdle()

        assertEquals(ExamAttemptStatus.GRADED, vm.uiState.value.status)
        assertEquals(88, vm.uiState.value.totalScore)
        assertEquals(listOf("q-1"), vm.uiState.value.questions.map { it.id })
        assertTrue(vm.uiState.value.resultsVisible)
        assertTrue(vm.uiState.value.showPoints)
        assertEquals(75, vm.uiState.value.passingScore)
        assertFalse(vm.uiState.value.isLoading)
    }

    /**
     * The exam config is fetched independently of the attempt, so a failure there must not break the
     * screen — it just leaves the reveal flags at their safe-default false, which reads as "results
     * withheld". It is not the attempt's error and must not be shown as one.
     */
    @Test
    fun `a failed config fetch withholds the results without raising an error`() = runTest {
        repository.attemptAnswer = {
            Resource.Success(examAttemptDetail(status = ExamAttemptStatus.GRADED, totalScore = 88))
        }
        repository.examDetailAnswer = { Resource.Error("Masalah koneksi internet") }

        val vm = started()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showResults)
        assertFalse(vm.uiState.value.showPoints)
        assertNull(vm.uiState.value.passingScore)
        assertNull("a config failure is not the attempt's error", vm.uiState.value.error)
        assertFalse(vm.uiState.value.resultsVisible)
        assertTrue(vm.uiState.value.isHiddenByTeacher)
        assertEquals(88, vm.uiState.value.totalScore)
    }

    @Test
    fun `a failed attempt fetch is an error the student can retry`() = runTest {
        repository.attemptAnswer = { Resource.Error("Terjadi kesalahan server") }

        val vm = started()
        advanceUntilIdle()

        assertEquals("Terjadi kesalahan server", vm.uiState.value.error)
        assertFalse(vm.uiState.value.attemptUnreachable)
        assertFalse(vm.uiState.value.isLoading)

        repository.attemptAnswer = { Resource.Success(examAttemptDetail(status = ExamAttemptStatus.GRADED)) }
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(2, repository.attemptCalls.size)
        assertEquals(2, repository.examDetailCalls.size)
    }

    @Test
    fun `the spinner is up while the attempt is in flight`() = runTest {
        repository.attemptInFlight = CompletableDeferred()

        val vm = started()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoading)

        repository.attemptInFlight!!.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
    }

    // ---- an attempt that was reset out from under the student ---------------------------------------

    /**
     * CR-646 deletes the attempt row on a reset, so the id this screen was opened with — from the
     * list, the detail screen, or a submit that happened before the reset — resolves to a 404 and
     * always will. The screen explains itself instead of offering a "Coba lagi" that cannot help.
     */
    @Test
    fun `a reset attempt is marked unreachable, not merely failed`() = runTest {
        val gone = CbtErrors.examAttemptErrorMessage(404, errorBody(CbtErrors.ATTEMPT_GONE_CODE))
        repository.attemptAnswer = { Resource.Error(gone) }

        val vm = started()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.attemptUnreachable)
        assertEquals("which refusal it was is still carried", gone, vm.uiState.value.error)
    }

    @Test
    fun `a lost roster place reads as unreachable too`() = runTest {
        val lost = CbtErrors.examAttemptErrorMessage(403, errorBody(CbtErrors.NOT_ATTEMPT_OWNER_CODE))
        repository.attemptAnswer = { Resource.Error(lost) }

        val vm = started()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.attemptUnreachable)
    }

    @Test
    fun `retry is a no-op once the attempt is unreachable`() = runTest {
        repository.attemptAnswer = {
            Resource.Error(CbtErrors.examAttemptErrorMessage(404, errorBody(CbtErrors.ATTEMPT_GONE_CODE)))
        }

        val vm = started()
        advanceUntilIdle()
        val readsSoFar = repository.attemptCalls.size

        vm.retry()
        advanceUntilIdle()

        assertEquals(readsSoFar, repository.attemptCalls.size)
    }

    @Test
    fun `a locked lockout opened from the runner shows as locked before its own fetch lands`() =
        runTest {
            repository.attemptInFlight = CompletableDeferred()

            val vm = started(locked = true)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.navLocked)
            assertTrue(vm.uiState.value.effectiveLocked)
            assertFalse(vm.uiState.value.resultsVisible)
        }
}
