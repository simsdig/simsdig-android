package com.android.feature.cbt.ui.examrunner

import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.QuestionOption
import com.android.core.question.model.QuestionType
import com.android.feature.cbt.ExamRunnerHarness
import com.android.feature.cbt.examAttemptDetail
import com.android.feature.cbt.question
import com.android.feature.cbt.record
import com.android.feature.cbt.runnerTest
import com.android.feature.cbt.settle
import com.android.feature.cbt.settleAfter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** An autosave the server stored only in part, refusing a Pilihan Ganda Kompleks answer over its limit (SG-348). */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamRunnerPickLimitTest {

    private val harness = ExamRunnerHarness()
    private val repository = harness.repository

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a refused answer is warned about by its number and never resent`() = harness.runnerTest {
        val vm = twoQuestionRunner()
        val effects = record(vm.effect)
        repository.saveAnswer = { Resource.Success(setOf("q-ma")) }

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        vm.selectAnswer("q-ma", AnswerResponse.MultipleChoice(setOf("a", "b", "c")))
        settleAfter(800)
        settleAfter(60_000)

        assertEquals("resending it unchanged would be refused every time", 1, repository.saveCalls.size)
        assertEquals(setOf("q-ma"), vm.uiState.value.refusedQuestionIds)
        val warning = effects.filterIsInstance<ExamRunnerEffect.ShowAnswersRefused>().single()
        assertTrue(warning.message, warning.message.startsWith("Jawaban soal nomor 2 tidak tersimpan"))
    }

    @Test
    fun `a refused answer does not hold back the submit, which names it instead`() = harness.runnerTest {
        val vm = twoQuestionRunner()
        repository.saveAnswer = { Resource.Success(setOf("q-ma")) }

        vm.selectAnswer("q-ma", AnswerResponse.MultipleChoice(setOf("a", "b", "c")))
        settleAfter(800)

        assertEquals(
            "Jawaban soal nomor 2 belum tersimpan karena pilihannya melebihi batas.",
            vm.uiState.value.unsavedPickNote,
        )
        assertEquals("the refused answer is not on the server", 2, vm.uiState.value.unansweredCount)
        vm.submit()
        settle()

        assertEquals(listOf("attempt-1"), repository.submitCalls)
    }

    @Test
    fun `the warning goes once the student fixes the answer and it is stored`() = harness.runnerTest {
        val vm = twoQuestionRunner()
        repository.saveAnswer = { call -> Resource.Success(if (call == 1) setOf("q-ma") else emptySet()) }

        vm.selectAnswer("q-ma", AnswerResponse.MultipleChoice(setOf("a", "b", "c")))
        settleAfter(800)
        vm.selectAnswer("q-ma", AnswerResponse.MultipleChoice(setOf("a", "b")))
        settleAfter(800)

        assertEquals(2, repository.saveCalls.size)
        assertEquals(emptySet<String>(), vm.uiState.value.refusedQuestionIds)
        assertNull(vm.uiState.value.unsavedPickNote)
    }

    @Test
    fun `a refusal only touches the ids that save sent`() = harness.runnerTest {
        val vm = twoQuestionRunner()
        val effects = record(vm.effect)
        repository.saveAnswer = { Resource.Success(setOf("q-elsewhere")) }

        vm.selectAnswer("q-1", AnswerResponse.SingleChoice("opt-a"))
        settleAfter(800)

        assertEquals(emptySet<String>(), vm.uiState.value.refusedQuestionIds)
        assertTrue(effects.filterIsInstance<ExamRunnerEffect.ShowAnswersRefused>().isEmpty())
    }

    @Test
    fun `a refusal of an answer the student changed while it was saving is not warned about`() =
        harness.runnerTest {
            val vm = twoQuestionRunner()
            val effects = record(vm.effect)
            repository.saveInFlight = CompletableDeferred()
            repository.saveAnswer = { call -> Resource.Success(if (call == 1) setOf("q-ma") else emptySet()) }

            vm.selectAnswer("q-ma", AnswerResponse.MultipleChoice(setOf("a", "b", "c")))
            settleAfter(800)
            vm.selectAnswer("q-ma", AnswerResponse.MultipleChoice(setOf("a", "b")))
            repository.saveInFlight!!.complete(Unit)
            settle()

            assertEquals(emptySet<String>(), vm.uiState.value.refusedQuestionIds)
            assertTrue(effects.filterIsInstance<ExamRunnerEffect.ShowAnswersRefused>().isEmpty())

            settleAfter(800)
            assertEquals(
                "the edited answer goes out on the next cycle",
                AnswerResponse.MultipleChoice(setOf("a", "b")),
                repository.saveCalls.last()["q-ma"],
            )
        }

    @Test
    fun `the navigator and the counter agree that a refused answer is not answered`() = harness.runnerTest {
        val vm = twoQuestionRunner()
        repository.saveAnswer = { Resource.Success(setOf("q-ma")) }

        vm.selectAnswer("q-ma", AnswerResponse.MultipleChoice(setOf("a", "b", "c")))
        settleAfter(800)

        val state = vm.uiState.value
        assertFalse(state.isAnswered(state.questions[1]))
        assertEquals(0, state.answeredCount)
    }

    private fun TestScope.twoQuestionRunner(): ExamRunnerViewModel {
        repository.attemptAnswer = {
            Resource.Success(
                examAttemptDetail(
                    questions = listOf(
                        question(id = "q-1"),
                        question(
                            id = "q-ma",
                            order = 2,
                            type = QuestionType.MULTIPLE_ANSWER,
                            options = listOf("a", "b", "c").map { QuestionOption(it, it) },
                        ),
                    ),
                ),
            )
        }
        val vm = harness.started()
        settle()
        return vm
    }
}
