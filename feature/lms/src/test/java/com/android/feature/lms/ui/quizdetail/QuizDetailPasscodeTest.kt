package com.android.feature.lms.ui.quizdetail

import com.android.feature.lms.data.repository.LmsErrors
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.usecase.GetQuizAttemptsUseCase
import com.android.feature.lms.domain.usecase.GetQuizDetailUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.quiz
import com.android.feature.lms.quizAttemptSummary
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import com.android.feature.lms.strictQuiz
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
 * The access code of a strict quiz (SG-253), asked on the detail screen before a fresh start.
 *
 * The start that carries the code runs here rather than on the taking screen, so a wrong code comes
 * back to the same dialog with what the student typed still in it. A resume never asks: a code the
 * teacher rotates mid-attempt must not lock anyone out of the attempt they already hold.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizDetailPasscodeTest {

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
    fun `a loose quiz goes straight to taking with no prompt`() = runTest {
        val vm = loaded(quiz())
        val effects = record(vm.effect)

        vm.startOrResume()

        assertFalse(vm.uiState.value.passcodePromptVisible)
        assertEquals(listOf<QuizDetailEffect>(QuizDetailEffect.NavigateToTaking("quiz-1")), effects)
    }

    /** Integrity without a code still starts through the taking screen, which names its surface. */
    @Test
    fun `a strict quiz without a code goes straight to taking`() = runTest {
        val vm = loaded(strictQuiz(requiresPasscode = false))
        val effects = record(vm.effect)

        vm.startOrResume()

        assertFalse(vm.uiState.value.passcodePromptVisible)
        assertEquals(listOf<QuizDetailEffect>(QuizDetailEffect.NavigateToTaking("quiz-1")), effects)
    }

    @Test
    fun `a quiz that needs a code asks for it and starts nothing yet`() = runTest {
        val vm = loaded(strictQuiz())
        val effects = record(vm.effect)

        vm.startOrResume()

        assertTrue(vm.uiState.value.passcodePromptVisible)
        assertTrue(effects.isEmpty())
        assertFalse("startOrResumeQuizAttempt" in repository.calls)
    }

    @Test
    fun `an open attempt is resumed without a code`() = runTest {
        repository.quizAttemptsAnswer = {
            Resource.Success(listOf(quizAttemptSummary(id = "attempt-9", status = QuizAttemptStatus.IN_PROGRESS)))
        }
        val vm = loaded(strictQuiz())
        val effects = record(vm.effect)

        vm.startOrResume()
        vm.openAttempt("attempt-9")

        assertFalse(vm.uiState.value.passcodePromptVisible)
        assertEquals(
            listOf<QuizDetailEffect>(
                QuizDetailEffect.NavigateToAttempt("attempt-9"),
                QuizDetailEffect.NavigateToAttempt("attempt-9"),
            ),
            effects,
        )
    }

    @Test
    fun `a blank code is refused here, without asking the server`() = runTest {
        val vm = prompted()

        vm.onPasscodeChange("   ")
        vm.submitPasscode()
        advanceUntilIdle()

        assertEquals("Masukkan kode akses kuis", vm.uiState.value.startError)
        assertTrue(repository.startPasscodes.isEmpty())
    }

    /** The field shapes what is typed the way the exam's does: upper case, capped. */
    @Test
    fun `the code is upper-cased and typing clears the last error`() = runTest {
        val vm = prompted()
        vm.submitPasscode()

        vm.onPasscodeChange("abc123")

        assertEquals("ABC123", vm.uiState.value.passcode)
        assertNull(vm.uiState.value.startError)
    }

    @Test
    fun `a wrong code shows the server's sentence and keeps what was typed`() = runTest {
        repository.startAttemptAnswer = { Resource.Error("Kode akses salah (quiz/start E-370025 400)") }
        val vm = prompted()
        val effects = record(vm.effect)

        vm.onPasscodeChange("WRONG1")
        vm.submitPasscode()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("Kode akses salah (quiz/start E-370025 400)", state.startError)
        assertEquals("WRONG1", state.passcode)
        assertTrue(state.passcodePromptVisible)
        assertFalse(state.isStarting)
        assertTrue(effects.isEmpty())
        assertEquals(listOf<String?>("WRONG1"), repository.startPasscodes)
    }

    @Test
    fun `a start refused for the device keeps the prompt and the code`() = runTest {
        val refusal = "${LmsErrors.QUIZ_INTEGRITY_EMULATOR} (E-370041)"
        repository.startAttemptAnswer = { Resource.Error(refusal, code = "E-370041") }
        val vm = prompted()
        val effects = record(vm.effect)

        vm.onPasscodeChange("ABCDEF")
        vm.submitPasscode()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(refusal, state.startError)
        assertEquals("ABCDEF", state.passcode)
        assertTrue(state.passcodePromptVisible)
        assertFalse(state.isStarting)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `the right code starts the attempt, closes the prompt and opens the taking screen`() = runTest {
        val vm = prompted()
        val effects = record(vm.effect)

        vm.onPasscodeChange("ABCDEF")
        vm.submitPasscode()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.passcodePromptVisible)
        assertFalse(state.isStarting)
        assertEquals("", state.passcode)
        assertEquals(listOf<String?>("ABCDEF"), repository.startPasscodes)
        assertEquals(listOf<QuizDetailEffect>(QuizDetailEffect.NavigateToAttempt("attempt-1")), effects)
    }

    @Test
    fun `dismissing the prompt starts nothing`() = runTest {
        val vm = prompted()

        vm.onPasscodeChange("ABCDEF")
        vm.dismissPasscodePrompt()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.passcodePromptVisible)
        assertTrue(repository.startPasscodes.isEmpty())
    }

    // ---- harness ----

    @Test
    fun `a start the server answers with 404 closes the prompt and turns unavailable`() = runTest {
        repository.startAttemptAnswer = {
            Resource.Error(LmsErrors.QUIZ_UNAVAILABLE, code = LmsErrors.QUIZ_NOT_FOUND_CODE)
        }
        val vm = prompted()
        val effects = record(vm.effect)

        vm.onPasscodeChange("ABCDEF")
        vm.submitPasscode()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.isUnavailable)
        assertFalse(state.passcodePromptVisible)
        assertFalse(state.isStarting)
        assertTrue(effects.isEmpty())
    }

    private fun TestScope.loaded(quiz: Quiz): QuizDetailViewModel {
        repository.quizDetailAnswer = { Resource.Success(quiz) }
        val session = mockk<SessionRepository>()
        every { session.getAbilityFlow() } returns flowOf(Ability.from(listOf("submit:coursework")))
        coEvery { session.getCachedUserId() } returns "student-b"
        return QuizDetailViewModel(
            GetQuizDetailUseCase(repository),
            GetQuizAttemptsUseCase(repository),
            session,
            StartQuizAttemptUseCase(repository),
            mockk(),
        ).also {
            it.load("quiz-1")
            advanceUntilIdle()
        }
    }

    private fun TestScope.prompted(): QuizDetailViewModel = loaded(strictQuiz()).also {
        it.startOrResume()
        assertTrue(it.uiState.value.passcodePromptVisible)
    }
}
