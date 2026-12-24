package com.android.feature.lms.ui.quizattempt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.android.core.common.Resource
import com.android.core.common.time.ServerClock
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.FakeLmsRepository
import com.android.feature.lms.domain.model.QuizAttemptDetail
import com.android.feature.lms.domain.usecase.GetQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.ReportQuizAppSwitchUseCase
import com.android.feature.lms.domain.usecase.ReportQuizLocationUseCase
import com.android.feature.lms.domain.usecase.SaveQuizAnswersUseCase
import com.android.feature.lms.domain.usecase.StartQuizAttemptUseCase
import com.android.feature.lms.domain.usecase.SubmitQuizAttemptUseCase
import com.android.feature.lms.essayQuestion
import com.android.feature.lms.multipleAnswerQuestion
import com.android.feature.lms.quizAttemptDetail
import com.android.feature.lms.record
import com.android.feature.lms.silenceAndroidLog
import com.android.feature.lms.tickingViewModelTest
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** An autosave the server stored only in part, refusing a Pilihan Ganda Kompleks answer over its limit (SG-348). */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizAttemptPickLimitTest {

    private val repository = FakeLmsRepository()
    private val built = mutableListOf<ViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        silenceAndroidLog()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a refused answer is warned about by its number and never resent`() = quizTest {
        val vm = twoQuestionQuiz()
        val effects = record(vm.effect)
        repository.saveQuizAnswersAnswer = { Resource.Success(setOf("ma-1")) }

        vm.onAnswerChange("essay-1", AnswerResponse.Essay("Jawaban"))
        vm.onAnswerChange("ma-1", AnswerResponse.MultipleChoice(setOf("opt-a", "opt-b", "opt-c")))
        advanceTimeBy(900)
        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()

        assertEquals("resending it unchanged would be refused every time", 1, repository.savedQuizAnswers.size)
        assertEquals(setOf("ma-1"), vm.uiState.value.refusedQuestionIds)
        val warning = effects.filterIsInstance<QuizAttemptEffect.ShowAnswersRefused>().single()
        assertTrue(warning.message, warning.message.startsWith("Jawaban soal nomor 2 tidak tersimpan"))
        assertEquals(
            "Jawaban soal nomor 2 belum tersimpan karena pilihannya melebihi batas.",
            vm.uiState.value.unsavedPickNote,
        )
        assertEquals("the refused answer is not on the server", 1, vm.uiState.value.answeredCount)
    }

    @Test
    fun `the warning goes once the student fixes the answer and it is stored`() = quizTest {
        val vm = twoQuestionQuiz()
        var call = 0
        repository.saveQuizAnswersAnswer = { Resource.Success(if (++call == 1) setOf("ma-1") else emptySet()) }

        vm.onAnswerChange("ma-1", AnswerResponse.MultipleChoice(setOf("opt-a", "opt-b", "opt-c")))
        advanceTimeBy(900)
        runCurrent()
        vm.onAnswerChange("ma-1", AnswerResponse.MultipleChoice(setOf("opt-a", "opt-b")))
        advanceTimeBy(900)
        runCurrent()

        assertEquals(2, repository.savedQuizAnswers.size)
        assertEquals(emptySet<String>(), vm.uiState.value.refusedQuestionIds)
        assertNull(vm.uiState.value.unsavedPickNote)
    }

    private fun quizTest(body: suspend TestScope.() -> Unit) = tickingViewModelTest(built, body)

    private fun TestScope.twoQuestionQuiz(): QuizAttemptViewModel = startedWith(
        quizAttemptDetail(questions = listOf(essayQuestion("essay-1"), multipleAnswerQuestion("ma-1", order = 2))),
    )

    private fun TestScope.startedWith(attempt: QuizAttemptDetail): QuizAttemptViewModel {
        repository.startAttemptAnswer = { Resource.Success(attempt) }
        return QuizAttemptViewModel(
            StartQuizAttemptUseCase(repository),
            GetQuizAttemptUseCase(repository),
            SaveQuizAnswersUseCase(repository),
            SubmitQuizAttemptUseCase(repository),
            ReportQuizAppSwitchUseCase(repository),
            ReportQuizLocationUseCase(repository),
            mockk(),
            ServerClock(elapsedRealtime = { 0L }),
            SavedStateHandle(),
        ).also {
            built += it
            it.start("quiz-1", null)
            runCurrent()
        }
    }
}
