package com.android.feature.lms.ui.quizdetail

import com.android.feature.lms.data.repository.LmsErrors
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.groupQuiz
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizLastAttempt
import com.android.feature.lms.domain.usecase.GetQuizAttemptsUseCase
import com.android.feature.lms.domain.usecase.GetQuizDetailUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.quiz
import com.android.feature.lms.quizAttemptSummary
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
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
 * The kuis overview, where two independent reads decide what the CTA says.
 *
 * Both loaders share one rule: a failed *re*load keeps whatever is already on screen, because an
 * error page would throw away facts the student can still read. The attempt list adds a second rule
 * on top — `attemptsLoaded` stays false on failure, so the start button is never offered off a list
 * that could not be confirmed. Between them that is what keeps a flaky network from spending an
 * attempt the student already has open.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLmsRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- who is looking ----

    @Test
    fun `a student holding the literal grant gets the student view`() = runTest {
        val vm = loaded(permissions = listOf("submit:coursework"))

        assertTrue(vm.uiState.value.isStudent)
    }

    /**
     * `canExactly`, not `can`: an admin holding `manage:all` administers the course without being one
     * of its candidates, so they get the read-only view instead of a start button the server would
     * refuse as "not enrolled".
     */
    @Test
    fun `an admin holding a broader grant is not a student`() = runTest {
        val vm = loaded(permissions = listOf("manage:all"))

        assertFalse(vm.uiState.value.isStudent)
    }

    @Test
    fun `a teacher who owns the course is not a candidate either`() = runTest {
        val vm = loaded(permissions = listOf("own:course", "manage:course"))

        assertFalse(vm.uiState.value.isStudent)
    }

    // ---- the two reads ----

    @Test
    fun `the screen reads the quiz and its attempts once`() = runTest {
        val vm = viewModel()

        vm.load("quiz-1")
        vm.load("quiz-1")
        advanceUntilIdle()

        assertEquals(1, repository.calls.count { it == "getQuizDetail" })
        assertEquals(1, repository.calls.count { it == "getQuizAttempts" })
        assertEquals("quiz-1", vm.uiState.value.quiz?.id)
    }

    @Test
    fun `a refresh re-reads both halves`() = runTest {
        val vm = loaded()

        vm.refresh()
        assertTrue(vm.uiState.value.isRefreshing)
        advanceUntilIdle()

        assertEquals(2, repository.calls.count { it == "getQuizDetail" })
        assertEquals(2, repository.calls.count { it == "getQuizAttempts" })
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `a first read that fails is the one that shows an error`() = runTest {
        repository.quizDetailAnswer = { Resource.Error("Masalah koneksi internet") }
        repository.quizAttemptsAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        vm.load("quiz-1")
        advanceUntilIdle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.quizError)
        assertEquals("Masalah koneksi internet", vm.uiState.value.attemptsError)
        assertFalse("nothing was confirmed, so nothing may be started", vm.uiState.value.attemptsLoaded)
        assertFalse(vm.uiState.value.canStart)
    }

    /** A failed reload keeps the quiz on screen — an error page would throw away readable facts. */
    @Test
    fun `a failed reload leaves the quiz that is already on screen alone`() = runTest {
        val vm = loaded()
        repository.quizDetailAnswer = { Resource.Error("Masalah koneksi internet") }

        vm.refresh()
        advanceUntilIdle()

        assertEquals("quiz-1", vm.uiState.value.quiz?.id)
        assertNull("there is still something readable, so no error is shown", vm.uiState.value.quizError)
    }

    @Test
    fun `a failed reload leaves the attempt history that is already on screen alone`() = runTest {
        repository.quizAttemptsAnswer = { Resource.Success(listOf(quizAttemptSummary())) }
        val vm = loaded()
        repository.quizAttemptsAnswer = { Resource.Error("Masalah koneksi internet") }

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf("attempt-1"), vm.uiState.value.attempts.map { it.id })
        assertNull(vm.uiState.value.attemptsError)
    }

    @Test
    fun `a settled empty attempt list is what unlocks the start button`() = runTest {
        val vm = loaded()

        assertTrue(vm.uiState.value.attemptsLoaded)
        assertTrue(vm.uiState.value.canStart)
    }

    // ---- navigation ----

    /** An attempt still open is resumed on the taking screen, not opened as a finished result. */
    @Test
    fun `an in-progress attempt is opened for taking, by quiz id`() = runTest {
        repository.quizAttemptsAnswer = {
            Resource.Success(listOf(quizAttemptSummary(id = "attempt-9", status = QuizAttemptStatus.IN_PROGRESS)))
        }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.openAttempt("attempt-9")
        advanceUntilIdle()

        assertEquals(listOf(QuizDetailEffect.NavigateToTaking("quiz-1")), effects)
    }

    /** A teammate's live group attempt opens to its starter only; the server refuses everyone else. */
    @Test
    fun `a teammate's in-progress group attempt opens nothing`() = runTest {
        repository.quizAttemptsAnswer = {
            Resource.Success(
                listOf(quizAttemptSummary(id = "attempt-9", status = QuizAttemptStatus.IN_PROGRESS, isOwn = false)),
            )
        }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.openAttempt("attempt-9")
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
    }

    /** The quiz names who started its live attempt; the screen tells it from the signed-in student. */
    @Test
    fun `a teammate's live attempt on the quiz blocks the start once the student is known`() = runTest {
        val vm = loaded(
            quiz = groupQuiz(
                myLastAttempt = QuizLastAttempt(
                    id = "attempt-9",
                    status = QuizAttemptStatus.IN_PROGRESS,
                    totalScore = null,
                    startedById = "student-a",
                    startedByName = "Ani",
                ),
            ),
        )

        assertEquals("student-b", vm.uiState.value.currentUserId)
        assertFalse(vm.uiState.value.canStart)
        assertEquals("Sedang dikerjakan oleh Ani", vm.uiState.value.teammateNotice)
    }

    /** After the group submits, a credited teammate opens the group's result like their own. */
    @Test
    fun `a teammate's handed-in group attempt is opened as its result`() = runTest {
        repository.quizAttemptsAnswer = {
            Resource.Success(
                listOf(quizAttemptSummary(id = "attempt-9", status = QuizAttemptStatus.GRADED, isOwn = false)),
            )
        }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.openAttempt("attempt-9")
        advanceUntilIdle()

        assertEquals(listOf(QuizDetailEffect.NavigateToAttemptResult("attempt-9")), effects)
    }

    @Test
    fun `a finished attempt is opened as its own result`() = runTest {
        repository.quizAttemptsAnswer = {
            Resource.Success(listOf(quizAttemptSummary(id = "attempt-9", status = QuizAttemptStatus.GRADED)))
        }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.openAttempt("attempt-9")
        advanceUntilIdle()

        assertEquals(listOf(QuizDetailEffect.NavigateToAttemptResult("attempt-9")), effects)
    }

    @Test
    fun `an attempt the list has never heard of is opened as a result, not resumed`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.openAttempt("attempt-unknown")
        advanceUntilIdle()

        assertEquals(listOf(QuizDetailEffect.NavigateToAttemptResult("attempt-unknown")), effects)
    }

    /** One CTA for both cases — the repository decides between resuming and starting, not the screen. */
    @Test
    fun `the CTA always navigates by quiz id and lets the repository choose`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.startOrResume()
        vm.back()
        advanceUntilIdle()

        assertEquals(
            listOf(QuizDetailEffect.NavigateToTaking("quiz-1"), QuizDetailEffect.NavigateBack),
            effects,
        )
    }

    // ---- harness ----

    // ---- unavailable (SG-353) ----

    private fun notFound() = Resource.Error<Quiz>(LmsErrors.QUIZ_UNAVAILABLE, code = LmsErrors.QUIZ_NOT_FOUND_CODE)

    @Test
    fun `a 404 on the first read is unavailable and offers no start`() = runTest {
        repository.quizDetailAnswer = { notFound() }
        repository.quizAttemptsAnswer = {
            Resource.Error(LmsErrors.QUIZ_UNAVAILABLE, code = LmsErrors.QUIZ_NOT_FOUND_CODE)
        }
        val vm = viewModel()
        vm.load("quiz-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnavailable)
        assertNull(vm.uiState.value.quiz)
        assertFalse(vm.uiState.value.canStart)
    }

    @Test
    fun `a quiz read that succeeds while the attempts read meets the 404 still turns unavailable`() = runTest {
        repository.quizAttemptsAnswer = {
            Resource.Error(LmsErrors.QUIZ_UNAVAILABLE, code = LmsErrors.QUIZ_NOT_FOUND_CODE)
        }
        val vm = viewModel()
        vm.load("quiz-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnavailable)
        assertNull(vm.uiState.value.quiz)
        assertFalse(vm.uiState.value.canStart)
    }

    @Test
    fun `a later quiz read does not bring an unavailable quiz back`() = runTest {
        repository.quizAttemptsAnswer = {
            Resource.Error(LmsErrors.QUIZ_UNAVAILABLE, code = LmsErrors.QUIZ_NOT_FOUND_CODE)
        }
        val vm = viewModel()
        vm.load("quiz-1")
        advanceUntilIdle()

        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnavailable)
        assertNull(vm.uiState.value.quiz)
    }

    @Test
    fun `a reload that meets the 404 drops the quiz that was on screen`() = runTest {
        val vm = loaded()
        repository.quizDetailAnswer = { notFound() }

        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnavailable)
        assertNull(vm.uiState.value.quiz)
        assertFalse(vm.uiState.value.canStart)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `canStart is false while unavailable even with everything else in place`() = runTest {
        val vm = loaded()
        assertTrue(vm.uiState.value.canStart)

        assertFalse(vm.uiState.value.copy(isUnavailable = true).canStart)
    }

    @Test
    fun `a server error that is not a 404 still keeps the quiz`() = runTest {
        val vm = loaded()
        repository.quizDetailAnswer = { Resource.Error("Terjadi kesalahan server") }

        vm.refresh()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUnavailable)
        assertEquals("quiz-1", vm.uiState.value.quiz?.id)
    }

    private fun viewModel(permissions: List<String> = listOf("submit:coursework")): QuizDetailViewModel {
        val session = mockk<SessionRepository>()
        every { session.getAbilityFlow() } returns flowOf(Ability.from(permissions))
        coEvery { session.getCachedUserId() } returns "student-b"
        return QuizDetailViewModel(
            GetQuizDetailUseCase(repository),
            GetQuizAttemptsUseCase(repository),
            session,
            StartQuizAttemptUseCase(repository),
            mockk(),
        )
    }

    private fun TestScope.loaded(
        permissions: List<String> = listOf("submit:coursework"),
        quiz: Quiz = quiz(),
    ): QuizDetailViewModel {
        repository.quizDetailAnswer = { Resource.Success(quiz) }
        return viewModel(permissions).also {
            it.load("quiz-1")
            advanceUntilIdle()
        }
    }
}
