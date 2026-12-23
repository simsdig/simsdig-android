package com.android.feature.lms.ui.quizdetail

import com.android.feature.lms.FAR_FUTURE
import com.android.feature.lms.LONG_PAST
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizStatus
import com.android.feature.lms.quiz
import com.android.feature.lms.quizAttemptSummary
import com.android.feature.lms.strictQuiz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whether the kuis screen offers a start button, and what it says when it does not.
 *
 * [QuizDetailUiState.canStart] ANDs seven separate conditions, so every one of them is taken away on
 * its own below — a gate that only ever fails together with another is a gate nobody is testing.
 * `isLocked` is deliberately absent from that list: a not-yet-open quiz is left for the server to
 * refuse, because `isLocked` is a snapshot from load time and a client clock is not the authority on
 * when a window opens.
 */
class QuizDetailUiStateTest {

    // ---- canStart, one condition at a time ----

    @Test
    fun `a published quiz with a settled empty attempt list is startable`() {
        assertTrue(startable().canStart)
    }

    @Test
    fun `staff never get a start button, however startable the quiz is`() {
        assertFalse(startable().copy(isStudent = false).canStart)
    }

    /** A list that has not arrived cannot prove there is no attempt already open. */
    @Test
    fun `a quiz is not startable off an attempt list that has not landed`() {
        assertFalse(startable().copy(attemptsLoaded = false).canStart)
    }

    @Test
    fun `a quiz is not startable off an attempt list that failed to load`() {
        assertFalse(startable().copy(attemptsError = "Masalah koneksi internet").canStart)
    }

    @Test
    fun `a draft or closed quiz is not startable`() {
        assertFalse(startable().copy(quiz = quiz(status = QuizStatus.DRAFT)).canStart)
        assertFalse(startable().copy(quiz = quiz(status = QuizStatus.CLOSED)).canStart)
    }

    @Test
    fun `a quiz with no header at all is not startable`() {
        assertFalse(startable().copy(quiz = null).canStart)
    }

    /** Resuming is a different button; starting on top of an open attempt is the 409. */
    @Test
    fun `an attempt already in progress takes the start button away`() {
        val state = startable().copy(
            attempts = listOf(quizAttemptSummary(status = QuizAttemptStatus.IN_PROGRESS)),
        )

        assertFalse(state.canStart)
    }

    @Test
    fun `a spent attempt allowance takes the start button away`() {
        val state = startable().copy(
            quiz = quiz(maxAttempts = 2),
            attempts = listOf(quizAttemptSummary(id = "a-1", attemptNumber = 1), quizAttemptSummary(id = "a-2", attemptNumber = 2)),
        )

        assertTrue(state.limitReached)
        assertFalse(state.canStart)
    }

    @Test
    fun `a passed deadline takes the start button away`() {
        assertFalse(startable().copy(quiz = quiz(dueAt = LONG_PAST)).canStart)
    }

    /**
     * The deliberate omission: a PUBLISHED quiz before its `openAt` still shows the button, and the
     * server refuses the attempt. Pinned so the gate is not "tidied up" into `canStart` later.
     */
    @Test
    fun `a not-yet-open quiz is left for the server to refuse`() {
        val state = startable().copy(quiz = quiz(isLocked = true))

        assertTrue(state.canStart)
    }

    // ---- the pieces underneath ----

    @Test
    fun `the attempt limit is reached at the allowance, not past it`() {
        val one = startable().copy(quiz = quiz(maxAttempts = 2), attempts = listOf(quizAttemptSummary()))
        assertFalse(one.limitReached)

        assertTrue(one.copy(attempts = one.attempts + quizAttemptSummary(id = "a-2", attemptNumber = 2)).limitReached)
    }

    @Test
    fun `no quiz means no limit to reach`() {
        assertFalse(startable().copy(quiz = null, attempts = listOf(quizAttemptSummary())).limitReached)
    }

    @Test
    fun `a quiz with no deadline is never past due`() {
        assertFalse(startable().copy(quiz = quiz(dueAt = null)).pastDue)
    }

    /** Never lock a student out on a guess: a timestamp that will not parse reads as "not past". */
    @Test
    fun `an unreadable deadline reads as not past`() {
        assertFalse(startable().copy(quiz = quiz(dueAt = "besok pagi")).pastDue)
        assertTrue(startable().copy(quiz = quiz(dueAt = "besok pagi")).canStart)
    }

    @Test
    fun `the open attempt is the in-progress one, whichever position it holds`() {
        val state = startable().copy(
            attempts = listOf(
                quizAttemptSummary(id = "a-1", attemptNumber = 1),
                quizAttemptSummary(id = "a-2", attemptNumber = 2, status = QuizAttemptStatus.IN_PROGRESS),
            ),
        )

        assertEquals("a-2", state.inProgressAttempt?.id)
    }

    @Test
    fun `a history of finished attempts has no open one`() {
        assertNull(startable().copy(attempts = listOf(quizAttemptSummary())).inProgressAttempt)
    }

    // ---- statusNotice: at most one, and the right one ----

    @Test
    fun `a startable quiz says nothing extra`() {
        assertNull(startable().statusNotice)
    }

    @Test
    fun `a spent allowance is named`() {
        val state = startable().copy(
            quiz = quiz(maxAttempts = 1),
            attempts = listOf(quizAttemptSummary()),
        )

        assertEquals("Batas percobaan telah tercapai", state.statusNotice)
    }

    @Test
    fun `a passed deadline is named when there is nothing left to resume`() {
        val state = startable().copy(quiz = quiz(dueAt = LONG_PAST, maxAttempts = 3))

        assertEquals("Tenggat kuis telah berakhir", state.statusNotice)
    }

    /** An attempt still open outranks the deadline: the student can finish what they started. */
    @Test
    fun `a passed deadline is not announced over an attempt still in progress`() {
        val state = startable().copy(
            quiz = quiz(dueAt = LONG_PAST, maxAttempts = 3),
            attempts = listOf(quizAttemptSummary(status = QuizAttemptStatus.IN_PROGRESS)),
        )

        assertNull(state.statusNotice)
    }

    @Test
    fun `when both apply the spent allowance wins, so only one notice shows`() {
        val state = startable().copy(
            quiz = quiz(dueAt = LONG_PAST, maxAttempts = 1),
            attempts = listOf(quizAttemptSummary()),
        )

        assertTrue(state.limitReached)
        assertTrue(state.pastDue)
        assertEquals("Batas percobaan telah tercapai", state.statusNotice)
    }

    @Test
    fun `staff are told nothing, because none of it is about them`() {
        val state = startable().copy(
            isStudent = false,
            quiz = quiz(maxAttempts = 1, dueAt = LONG_PAST),
            attempts = listOf(quizAttemptSummary()),
        )

        assertNull(state.statusNotice)
    }

    // ---- strict quizzes (SG-253) ----

    /** A LOCKED attempt was scored and used a try: on a one-try quiz the start button is gone. */
    @Test
    fun `a locked attempt counts toward the attempt limit`() {
        val state = startable().copy(
            quiz = strictQuiz(),
            attempts = listOf(quizAttemptSummary(status = QuizAttemptStatus.LOCKED, totalScore = null)),
        )

        assertTrue(state.limitReached)
        assertFalse(state.canStart)
        assertNull(state.inProgressAttempt)
        assertEquals("Batas percobaan telah tercapai", state.statusNotice)
    }

    /** Scored like a submit, but the score stays hidden until a teacher decides: a reset clears it. */
    @Test
    fun `a locked attempt shows no score in the list`() {
        assertNull(quizAttemptSummary(status = QuizAttemptStatus.LOCKED, totalScore = 40).visibleScore)
        assertEquals(40, quizAttemptSummary(status = QuizAttemptStatus.GRADED, totalScore = 40).visibleScore)
    }

    /** A teacher's reset puts the same attempt back to IN_PROGRESS: it resumes, it is not restarted. */
    @Test
    fun `a reset attempt is the open one again`() {
        val state = startable().copy(
            quiz = strictQuiz(),
            attempts = listOf(quizAttemptSummary(id = "a-1", status = QuizAttemptStatus.IN_PROGRESS)),
        )

        assertEquals("a-1", state.inProgressAttempt?.id)
        assertFalse(state.canStart)
    }

    @Test
    fun `a loose quiz shows no strict rules`() {
        assertTrue(startable().strictRules.isEmpty())
    }

    @Test
    fun `the ketat preset lists the code, the lockdown, the leave limit and the one try`() {
        assertEquals(
            listOf(
                "Perlu kode akses dari guru untuk mulai",
                "Layar penuh dan tangkapan layar diblokir selama mengerjakan",
                "Kuis terkunci jika keluar dari aplikasi 3 kali",
                "Maksimal 1 kali percobaan",
            ),
            startable().copy(quiz = strictQuiz()).strictRules,
        )
    }

    /** "Kustom": a teacher may keep only the code; nothing is claimed that the quiz does not do. */
    @Test
    fun `a code-only quiz claims no lockdown`() {
        assertEquals(
            listOf("Perlu kode akses dari guru untuk mulai", "Maksimal 1 kali percobaan"),
            startable().copy(quiz = strictQuiz(enforceIntegrity = false)).strictRules,
        )
    }

    @Test
    fun `the app-only hint shows only when the browser is switched off`() {
        assertTrue(startable().copy(quiz = quiz(allowBrowser = false)).showsAppOnlyHint)
        assertFalse(startable().showsAppOnlyHint)
        assertFalse(startable().copy(quiz = null).showsAppOnlyHint)
    }

    @Test
    fun `a quiz closed to the browser starts from the app as usual`() {
        val state = startable().copy(quiz = quiz(allowBrowser = false))

        assertTrue(state.canStart)
        assertTrue(state.startEnabled)
        assertNull(state.statusNotice)
        assertTrue(state.strictRules.isEmpty())
    }

    @Test
    fun `a live attempt on a quiz closed to the browser is still the student's to continue`() {
        val attempt = quizAttemptSummary(status = QuizAttemptStatus.IN_PROGRESS)
        val state = startable().copy(quiz = quiz(allowBrowser = false), attempts = listOf(attempt))

        assertEquals(attempt, state.inProgressAttempt)
        assertTrue(state.showsAppOnlyHint)
    }

    /** Everything true, so each test below can take exactly one thing away. */
    private fun startable() = QuizDetailUiState(
        quiz = quiz(status = QuizStatus.PUBLISHED, dueAt = FAR_FUTURE, maxAttempts = 2),
        attempts = emptyList(),
        attemptsError = null,
        attemptsLoaded = true,
        isStudent = true,
    )
}
