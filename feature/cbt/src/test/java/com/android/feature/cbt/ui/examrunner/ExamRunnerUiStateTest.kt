package com.android.feature.cbt.ui.examrunner

import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.QuestionOption
import com.android.core.question.model.QuestionType
import com.android.feature.cbt.domain.model.DebugSetting
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegritySignal
import com.android.feature.cbt.question
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * `isLocked` and `canFinish` are the two lines that decide what a student can still do, and they are
 * deliberately not each other's negation.
 *
 * `isLocked` is the OR of nine reasons answering has stopped. `canFinish` excludes only four of
 * them, because the other five leave an attempt that is still open server-side and still needs
 * handing in: a timed-out paper, a blocked autosave, a mock-location block and an integrity block
 * all keep "Selesai Ujian" available. An app-switch lock and an unreachable attempt do not — the
 * first is already scored, the second has nothing left to submit to.
 */
class ExamRunnerUiStateTest {

    private val loaded = ExamRunnerUiState(
        isLoading = false,
        questions = listOf(question(id = "q-1"), question(id = "q-2")),
        answers = mapOf(
            "q-1" to AnswerResponse.SingleChoice(null),
            "q-2" to AnswerResponse.SingleChoice(null),
        ),
    )

    // ---- isLocked ------------------------------------------------------------------------------

    @Test
    fun `a freshly loaded attempt is not locked`() {
        assertFalse(loaded.isLocked)
        assertTrue(loaded.canFinish)
    }

    @Test
    fun `every one of the nine reasons locks answering on its own`() {
        val reasons = mapOf<String, ExamRunnerUiState>(
            "isTimeUp" to loaded.copy(isTimeUp = true),
            "isReadOnly" to loaded.copy(isReadOnly = true),
            "isSubmitting" to loaded.copy(isSubmitting = true),
            "isSubmitted" to loaded.copy(isSubmitted = true),
            "autosaveBlocked" to loaded.copy(autosaveBlocked = true),
            "isAppSwitchLocked" to loaded.copy(isAppSwitchLocked = true),
            "isMockLocationBlocked" to loaded.copy(isMockLocationBlocked = true),
            "integrityBlock" to loaded.copy(
                integrityBlock = ExamIntegrityFinding(ExamIntegritySignal.ROOT),
            ),
            "attemptUnreachable" to loaded.copy(attemptUnreachable = true),
        )

        assertEquals(9, reasons.size)
        reasons.forEach { (name, state) -> assertTrue(name, state.isLocked) }
    }

    @Test
    fun `only four of those nine also take the way out away`() {
        assertFalse(loaded.copy(isSubmitting = true).canFinish)
        assertFalse(loaded.copy(isSubmitted = true).canFinish)
        assertFalse(loaded.copy(isAppSwitchLocked = true).canFinish)
        assertFalse(loaded.copy(attemptUnreachable = true).canFinish)
    }

    @Test
    fun `a timed-out or autosave-blocked paper still has a way out`() {
        assertTrue(loaded.copy(isTimeUp = true).canFinish)
        assertTrue(loaded.copy(autosaveBlocked = true).canFinish)
        assertTrue(loaded.copy(isReadOnly = true).canFinish)
    }

    /**
     * The pair that is easiest to get wrong. Both are client-side blocks over an attempt the server
     * still considers IN_PROGRESS, so the student must be able to hand in what they had rather than
     * be stranded until the deadline.
     */
    @Test
    fun `a mock-location or integrity block still lets the student hand in`() {
        assertTrue(loaded.copy(isMockLocationBlocked = true).canFinish)
        assertTrue(
            loaded.copy(integrityBlock = ExamIntegrityFinding(ExamIntegritySignal.DEBUGGING)).canFinish,
        )
    }

    // ---- integrityActive -----------------------------------------------------------------------

    @Test
    fun `the lockdown is in force only on an integrity exam actually being sat`() {
        val enforcing = loaded.copy(enforceIntegrity = true)

        assertTrue(enforcing.integrityActive)
        assertFalse("an ordinary exam is sat normally", loaded.integrityActive)
        assertFalse("nothing to pin down while it loads", enforcing.copy(isLoading = true).integrityActive)
        assertFalse("nor over an error screen", enforcing.copy(error = "boom").integrityActive)
        assertFalse("pinning comes off the moment answering is over", enforcing.copy(isSubmitted = true).integrityActive)
    }

    // ---- the hand-in at the end of the time ----------------------------------------------------

    @Test
    fun `the hand-in is pending from the end of the time until the attempt is over`() {
        val timeUp = loaded.copy(isTimeUp = true)

        assertTrue(timeUp.isHandInPending)
        assertTrue(timeUp.copy(isSubmitting = true).isHandInPending)
        assertTrue("a refused save leaves the attempt open", timeUp.copy(autosaveBlocked = true).isHandInPending)
        assertFalse("still being answered", loaded.isHandInPending)
        assertFalse("a hand-in before the end has its own dialog", loaded.copy(isSubmitting = true).isHandInPending)
        assertFalse(timeUp.copy(isSubmitted = true).isHandInPending)
        assertFalse(timeUp.copy(isReadOnly = true).isHandInPending)
        assertFalse(timeUp.copy(isAppSwitchLocked = true).isHandInPending)
        assertFalse(timeUp.copy(attemptUnreachable = true).isHandInPending)
    }

    @Test
    fun `the page says how the hand-in stands`() {
        val timeUp = loaded.copy(isTimeUp = true, isSubmitting = true)
        val slow = timeUp.copy(isHandInSlow = true)
        val failed = slow.copy(submitError = "Masalah koneksi internet")

        assertEquals("Waktu ujian habis", timeUp.handInTitle)
        assertEquals("Mengumpulkan jawaban…", timeUp.handInMessage)
        assertEquals("Ujian belum terkumpul", slow.handInTitle)
        assertEquals("Koneksi internet lambat atau terputus. Aplikasi masih mencoba.", slow.handInMessage)
        assertEquals("Ujian belum terkumpul", failed.handInTitle)
        assertEquals(
            "Masalah koneksi internet\nAplikasi mencoba lagi otomatis. Jangan tutup halaman ini.",
            failed.handInMessage,
        )
    }

    // ---- the timer ring ------------------------------------------------------------------------

    @Test
    fun `the ring has no fraction before the countdown has ticked once`() {
        assertNull(loaded.timerFraction)
        assertNull(loaded.copy(remainingSeconds = 600).timerFraction)
        assertNull(loaded.copy(totalSeconds = 1200).timerFraction)
    }

    @Test
    fun `the ring is the share of the original window still left`() {
        val half = loaded.copy(remainingSeconds = 600, totalSeconds = 1200)

        assertEquals(0.5f, half.timerFraction!!, 0.0001f)
    }

    @Test
    fun `a zero-length window has no fraction rather than a division by zero`() {
        assertNull(loaded.copy(remainingSeconds = 0, totalSeconds = 0).timerFraction)
        assertNull(loaded.copy(remainingSeconds = 0, totalSeconds = -5).timerFraction)
    }

    @Test
    fun `a remaining time that outruns its denominator is clamped rather than overdrawn`() {
        // The denominator is whatever the first tick happened to see, so a resumed attempt can
        // legitimately report more time left than the ring was sized for.
        assertEquals(1f, loaded.copy(remainingSeconds = 2400, totalSeconds = 1200).timerFraction!!, 0.0001f)
        assertEquals(0f, loaded.copy(remainingSeconds = -30, totalSeconds = 1200).timerFraction!!, 0.0001f)
    }

    // ---- the progress counters -------------------------------------------------------------------

    @Test
    fun `an untouched paper counts every question as unanswered`() {
        assertEquals(0, loaded.answeredCount)
        assertEquals(2, loaded.unansweredCount)
    }

    @Test
    fun `a question counts as answered per its own type's rule`() {
        val state = loaded.copy(
            questions = listOf(
                question(id = "q-mc"),
                question(id = "q-essay", type = QuestionType.ESSAY, options = emptyList()),
                question(
                    id = "q-order",
                    type = QuestionType.ORDERING,
                    options = emptyList(),
                    orderingItems = listOf(QuestionOption("i-1", "i-1"), QuestionOption("i-2", "i-2")),
                ),
            ),
            answers = mapOf(
                "q-mc" to AnswerResponse.SingleChoice("opt-b"),
                "q-essay" to AnswerResponse.Essay("   "),
                // ORDERING reads as answered the moment every item is present — arranging it is
                // refining an answer, not creating one from nothing.
                "q-order" to AnswerResponse.Ordering(listOf("i-1", "i-2")),
            ),
        )

        assertEquals(2, state.answeredCount)
        assertEquals(1, state.unansweredCount)
    }

    @Test
    fun `a question with no entry at all is simply unanswered`() {
        val state = loaded.copy(answers = emptyMap())

        assertEquals(0, state.answeredCount)
        assertEquals(2, state.unansweredCount)
    }

    // ---- navigation and the untimed indicator ----------------------------------------------------

    @Test
    fun `the current question is null rather than an exception when the index is out of range`() {
        assertEquals("q-1", loaded.currentQuestion?.id)
        assertNull(loaded.copy(currentIndex = 9).currentQuestion)
        assertNull(loaded.copy(currentIndex = -1).currentQuestion)
        assertNull(loaded.copy(questions = emptyList()).currentQuestion)
    }

    @Test
    fun `the untimed indicator waits for the load to finish before it claims anything`() {
        assertTrue(loaded.isUnscheduled)
        assertFalse(
            "a null deadline means nothing yet while the attempt is still loading",
            loaded.copy(isLoading = true).isUnscheduled,
        )
        assertFalse(loaded.copy(error = "boom").isUnscheduled)
        assertFalse(loaded.copy(deadline = LocalDateTime.of(2026, 7, 21, 10, 0)).isUnscheduled)
    }

    // ---- the integrity lock banner (SG-460) -----------------------------------------------------

    @Test
    fun `the banner promises the exam carries on only for a block that lifts by itself`() {
        val display = loaded.copy(integrityBlock = ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY))
        val recording = loaded.copy(integrityBlock = ExamIntegrityFinding(ExamIntegritySignal.SCREEN_RECORDING))

        assertTrue(display.integrityBlockMessage!!.contains("Ujian lanjut sendiri"))
        assertFalse(recording.integrityBlockMessage!!.contains("Ujian lanjut sendiri"))
        assertNull(loaded.integrityBlockMessage)
    }

    @Test
    fun `developer options is offered for a debugging block, but not under an app-switch lock`() {
        val usb = ExamIntegrityFinding(
            ExamIntegritySignal.DEBUGGING,
            detail = "adb",
            debugSettings = setOf(DebugSetting.USB_DEBUGGING),
        )

        assertTrue(loaded.copy(integrityBlock = usb).offersDeveloperOptions)
        assertFalse(loaded.copy(integrityBlock = usb, isAppSwitchLocked = true).offersDeveloperOptions)
        assertFalse(
            loaded.copy(integrityBlock = ExamIntegrityFinding(ExamIntegritySignal.EXTERNAL_DISPLAY)).offersDeveloperOptions,
        )
    }
}
