package com.android.feature.lms.ui.quizattempt

import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.initialResponseFor
import com.android.feature.lms.choiceQuestion
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.essayQuestion
import com.android.feature.lms.orderingQuestion
import com.android.feature.lms.quizRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The counters and reveal flags the taking screen reads while a kuis is open.
 *
 * The one that surprises people is [QuizAttemptUiState.answeredCount]: an ORDERING question is
 * already "answered" before the student touches it, because the seeded response is the full
 * server-shuffled order rather than an empty list. That is deliberate (`core/question`: arranging an
 * order refines an answer instead of creating one), but it means the counter is not "questions the
 * student has looked at", and a test written on that assumption fails pointing at the wrong file.
 */
class QuizAttemptUiStateTest {

    // ---- isFinished ----

    /** A null status is "not loaded", not "done" — the screen must keep the taking view up. */
    @Test
    fun `an attempt with no status yet is not finished`() {
        assertFalse(QuizAttemptUiState().isFinished)
    }

    @Test
    fun `only a status past IN_PROGRESS finishes the attempt`() {
        assertFalse(QuizAttemptUiState(status = QuizAttemptStatus.IN_PROGRESS).isFinished)
        assertTrue(QuizAttemptUiState(status = QuizAttemptStatus.SUBMITTED).isFinished)
        assertTrue(QuizAttemptUiState(status = QuizAttemptStatus.GRADED).isFinished)
    }

    // ---- answeredCount ----

    @Test
    fun `an untouched ordering question already counts as answered`() {
        val state = seeded(orderingQuestion(id = "ordering-1"))

        assertEquals(1, state.answeredCount)
        assertEquals(0, state.unansweredCount)
    }

    @Test
    fun `an untouched essay and an untouched choice do not`() {
        val state = seeded(essayQuestion(id = "essay-1"), choiceQuestion(id = "choice-1", order = 2))

        assertEquals(0, state.answeredCount)
        assertEquals(2, state.unansweredCount)
    }

    /** Mixed is where the difference bites: the counter reads 1 of 2 before anything is typed. */
    @Test
    fun `a mixed attempt starts part-answered because of the ordering seed`() {
        val state = seeded(essayQuestion(id = "essay-1"), orderingQuestion(id = "ordering-1", order = 2))

        assertEquals(1, state.answeredCount)
        assertEquals(1, state.unansweredCount)
    }

    @Test
    fun `typing an essay moves it into the answered count`() {
        val state = seeded(essayQuestion(id = "essay-1"))

        val typed = state.copy(answers = mapOf("essay-1" to AnswerResponse.Essay("Karena turunannya nol")))
        val blank = state.copy(answers = mapOf("essay-1" to AnswerResponse.Essay("   ")))

        assertEquals(1, typed.answeredCount)
        assertEquals("whitespace is not an answer", 0, blank.answeredCount)
    }

    /** An ordering response that lost an item is no longer complete, so it stops counting. */
    @Test
    fun `a partial ordering response drops back out of the answered count`() {
        val question = orderingQuestion(id = "ordering-1")
        val state = QuizAttemptUiState(
            questions = listOf(question),
            answers = mapOf("ordering-1" to AnswerResponse.Ordering(listOf("item-a", "item-b"))),
        )

        assertEquals(0, state.answeredCount)
    }

    @Test
    fun `a question with no response entry at all is unanswered`() {
        val state = QuizAttemptUiState(questions = listOf(essayQuestion()), answers = emptyMap())

        assertEquals(0, state.answeredCount)
        assertEquals(1, state.unansweredCount)
    }

    // ---- the reveal flags ----

    /** Before the attempt lands there is no quiz to opt in, so nothing is revealed. */
    @Test
    fun `results and points stay hidden while there is no quiz`() {
        val state = QuizAttemptUiState(quiz = null, totalScore = 90)

        assertFalse(state.showResults)
        assertFalse(state.showPoints)
    }

    @Test
    fun `results and points follow the quiz's own opt-in`() {
        val revealing = QuizAttemptUiState(quiz = quizRef(showResults = true, showPoints = true))
        assertTrue(revealing.showResults)
        assertTrue(revealing.showPoints)

        val withholding = QuizAttemptUiState(quiz = quizRef(showResults = false, showPoints = false))
        assertFalse(withholding.showResults)
        assertFalse(withholding.showPoints)
    }

    // ---- isPassing ----

    @Test
    fun `passing needs both a score and a passing mark`() {
        assertNull("no score yet", QuizAttemptUiState(quiz = quizRef(passingScore = 70)).isPassing)
        assertNull("no passing mark set", QuizAttemptUiState(quiz = quizRef(passingScore = null), totalScore = 90).isPassing)
        assertNull("no quiz at all", QuizAttemptUiState(totalScore = 90).isPassing)
    }

    @Test
    fun `the passing mark itself passes`() {
        assertEquals(true, QuizAttemptUiState(quiz = quizRef(passingScore = 70), totalScore = 70).isPassing)
        assertEquals(true, QuizAttemptUiState(quiz = quizRef(passingScore = 70), totalScore = 90).isPassing)
        assertEquals(false, QuizAttemptUiState(quiz = quizRef(passingScore = 70), totalScore = 69).isPassing)
    }

    /** Every question gets a seeded entry on load, exactly as `QuizAttemptViewModel.apply` does it. */
    private fun seeded(vararg questions: Question) = QuizAttemptUiState(
        status = QuizAttemptStatus.IN_PROGRESS,
        quiz = quizRef(),
        questions = questions.toList(),
        answers = questions.associate { it.id to initialResponseFor(it) },
    )
}
