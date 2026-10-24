package com.android.feature.lms.ui.quizdetail

import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizAttemptSummary
import com.android.feature.lms.domain.model.QuizLastAttempt
import com.android.feature.lms.groupQuiz
import com.android.feature.lms.quiz
import com.android.feature.lms.quizAttemptSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the kuis screen offers on a group quiz (SG-264), where an attempt in the list is not always
 * the student's: one member starts it for the group, and only they may continue it.
 */
class QuizDetailGroupQuizTest {

    @Test
    fun `a teammate's live attempt replaces the start button with who is working`() {
        val state = loaded(
            groupQuiz(),
            quizAttemptSummary(status = QuizAttemptStatus.IN_PROGRESS, startedByName = "Ani", isOwn = false),
        )

        assertFalse(state.canStart)
        assertNull(state.inProgressAttempt)
        assertEquals("Sedang dikerjakan oleh Ani", state.teammateNotice)
    }

    @Test
    fun `the starter's own live attempt is theirs to continue, with no teammate notice`() {
        val state = loaded(
            groupQuiz(),
            quizAttemptSummary(id = "a-1", status = QuizAttemptStatus.IN_PROGRESS, startedByName = "Ani", isOwn = true),
        )

        assertEquals("a-1", state.inProgressAttempt?.id)
        assertNull(state.teammateNotice)
        assertFalse(state.canStart)
    }

    @Test
    fun `a teammate's notice still names someone when the starter's name is missing`() {
        val state = loaded(groupQuiz(), quizAttemptSummary(status = QuizAttemptStatus.IN_PROGRESS, isOwn = false))

        assertEquals("Sedang dikerjakan oleh anggota kelompokmu", state.teammateNotice)
    }

    /**
     * A student who joined late is credited none of the group's attempts, so the list is short while
     * the group's allowance is spent: `usedAttemptCount` decides, not the list.
     */
    @Test
    fun `the group's used attempts end the allowance and say it is the group's`() {
        val state = loaded(groupQuiz(maxAttempts = 2, usedAttemptCount = 2))

        assertTrue(state.limitReached)
        assertFalse(state.canStart)
        assertEquals("Kelompokmu sudah memakai semua percobaan", state.statusNotice)
    }

    @Test
    fun `a group with attempts left can start even when the list is already long`() {
        val state = loaded(
            groupQuiz(maxAttempts = 3, usedAttemptCount = 2),
            quizAttemptSummary(id = "a-1", attemptNumber = 1, isOwn = false),
            quizAttemptSummary(id = "a-2", attemptNumber = 2, isOwn = false),
        )

        assertFalse(state.limitReached)
        assertTrue(state.canStart)
    }

    @Test
    fun `a member in no group of the set hears the individual limit sentence`() {
        val state = loaded(groupQuiz(maxAttempts = 1, usedAttemptCount = 1, inGroup = false))

        assertEquals("Batas percobaan telah tercapai", state.statusNotice)
    }

    /** A backend from before SG-251 sends no `usedAttemptCount`; the list is then all the student's. */
    @Test
    fun `without a used count the attempt list still decides the limit`() {
        val state = loaded(
            quiz(maxAttempts = 1),
            quizAttemptSummary(),
        )

        assertTrue(state.limitReached)
        assertEquals("Batas percobaan telah tercapai", state.statusNotice)
    }

    @Test
    fun `the group section shows for students on a group quiz only`() {
        assertTrue(loaded(groupQuiz()).showsGroupSection)
        assertTrue(loaded(groupQuiz(inGroup = false)).showsGroupSection)
        assertFalse(loaded(quiz()).showsGroupSection)
        assertFalse(loaded(groupQuiz()).copy(isStudent = false).showsGroupSection)
    }

    @Test
    fun `a student in a group counts and titles the attempts as the group's`() {
        val state = loaded(groupQuiz(usedAttemptCount = 1), quizAttemptSummary(isOwn = false))

        assertEquals("Percobaan Kelompok", state.attemptsTitle)
        assertEquals("Percobaan kelompok" to 1, state.attemptCountFact)
    }

    @Test
    fun `an individual quiz keeps counting the student's own attempts`() {
        val state = loaded(quiz(), quizAttemptSummary(id = "a-1"), quizAttemptSummary(id = "a-2"))

        assertEquals("Percobaan Saya", state.attemptsTitle)
        assertEquals("Percobaan saya" to 2, state.attemptCountFact)
        assertEquals("Kamu belum mengerjakan kuis ini.", loaded(quiz()).emptyAttemptsText)
    }

    @Test
    fun `an empty list tells a late joiner apart from a group that has not started`() {
        assertEquals("Kelompokmu belum mengerjakan kuis ini.", loaded(groupQuiz(usedAttemptCount = 0)).emptyAttemptsText)
        assertEquals(
            "Percobaan kelompokmu dibuat sebelum kamu bergabung.",
            loaded(groupQuiz(usedAttemptCount = 1)).emptyAttemptsText,
        )
    }

    // ---- the quiz's own `myLastAttempt` (a second read beside the list) ----

    @Test
    fun `a teammate's live attempt named by the quiz blocks a start the list has not caught up with`() {
        val state = loaded(groupQuiz(myLastAttempt = liveAttempt(startedById = "student-a", startedByName = "Ani")))

        assertFalse(state.canStart)
        assertEquals("Sedang dikerjakan oleh Ani", state.teammateNotice)
    }

    @Test
    fun `the student's own live attempt named by the quiz is no teammate's`() {
        val state = loaded(groupQuiz(myLastAttempt = liveAttempt(startedById = ME)))

        assertNull(state.teammateNotice)
    }

    @Test
    fun `a handed-in attempt named by the quiz blocks nothing`() {
        val state = loaded(
            groupQuiz(myLastAttempt = liveAttempt(startedById = "student-a").copy(status = QuizAttemptStatus.GRADED)),
        )

        assertNull(state.teammateNotice)
        assertTrue(state.canStart)
    }

    // ---- notices that would contradict each other ----

    /** The live attempt already counts: "all used" over "being worked on" would read as finished. */
    @Test
    fun `a teammate working the group's last attempt hides the spent-allowance notice`() {
        val state = loaded(
            groupQuiz(maxAttempts = 1, usedAttemptCount = 1),
            quizAttemptSummary(status = QuizAttemptStatus.IN_PROGRESS, startedByName = "Ani", isOwn = false),
        )

        assertTrue(state.limitReached)
        assertNull(state.statusNotice)
        assertEquals("Sedang dikerjakan oleh Ani", state.teammateNotice)
    }

    @Test
    fun `the student's own live last attempt hides the spent-allowance notice`() {
        val state = loaded(quiz(maxAttempts = 1), quizAttemptSummary(status = QuizAttemptStatus.IN_PROGRESS))

        assertNull(state.statusNotice)
    }

    /** A failed quiz reload keeps an older `usedAttemptCount`; the fresh list must still end the allowance. */
    @Test
    fun `a stale used count does not reopen an allowance the attempt list shows is spent`() {
        val state = loaded(
            quiz(maxAttempts = 2, usedAttemptCount = 1),
            quizAttemptSummary(id = "a-1", attemptNumber = 1),
            quizAttemptSummary(id = "a-2", attemptNumber = 2),
        )

        assertTrue(state.limitReached)
        assertFalse(state.canStart)
    }

    private fun liveAttempt(startedById: String?, startedByName: String? = null) = QuizLastAttempt(
        id = "attempt-9",
        status = QuizAttemptStatus.IN_PROGRESS,
        totalScore = null,
        startedById = startedById,
        startedByName = startedByName,
    )

    private fun loaded(quiz: Quiz, vararg attempts: QuizAttemptSummary) =
        QuizDetailUiState(
            quiz = quiz,
            attempts = attempts.toList(),
            attemptsLoaded = true,
            isStudent = true,
            currentUserId = ME,
        )

    private companion object {
        const val ME = "student-b"
    }
}
