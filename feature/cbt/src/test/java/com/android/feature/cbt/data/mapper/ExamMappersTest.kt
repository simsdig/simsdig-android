package com.android.feature.cbt.data.mapper

import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.QuestionType
import com.android.feature.cbt.data.remote.dto.ExamOwnerDto
import com.android.feature.cbt.data.remote.dto.ExamSubjectDto
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.examAnswerDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptParticipantDto
import com.android.feature.cbt.examAttemptDetailDto
import com.android.feature.cbt.examAttemptDto
import com.android.feature.cbt.examAttemptSummaryDto
import com.android.feature.cbt.examDetailDto
import com.android.feature.cbt.examMeItemDto
import com.android.feature.cbt.fillBlankQuestionDto
import com.android.feature.cbt.integrityViolationResultDto
import com.android.feature.cbt.orderingQuestionDto
import com.android.feature.cbt.data.remote.dto.ExamAppSwitchResultDto
import com.android.feature.cbt.pinSchoolTimeZone
import com.android.feature.cbt.questionDto
import com.google.gson.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import java.util.TimeZone

/**
 * What the CBT wire mappers do with a payload that isn't perfect.
 *
 * Two different fallback postures live in here and the difference is the whole point. A *display*
 * field degrades — an unknown `displayStatus` reads as FINISHED, the safe end of its scale. An
 * *attempt status* does not: it returns null, and that null propagates out of
 * `toAttemptStartOrNull`/`toAttemptDetailOrNull`/`toSubmitResultOrNull` as a dropped payload, which the repository then reports as `UNEXPECTED_ERROR`. An unrecognised
 * attempt status is a failed load, not a degraded one — the runner would otherwise have to guess
 * whether the student may still write to it.
 */
class ExamMappersTest {

    private lateinit var previousZone: TimeZone

    @Before
    fun pinZone() {
        previousZone = pinSchoolTimeZone()
    }

    @After
    fun restoreZone() {
        TimeZone.setDefault(previousZone)
    }

    // ---- toDomainList ----

    @Test
    fun `a roster row with no id is dropped and the rest survive`() {
        val exams = ExamMappers.toDomainList(
            listOf(
                examMeItemDto(id = "exam-1"),
                examMeItemDto(id = null),
                examMeItemDto(id = "exam-2"),
            ),
        )

        assertEquals(listOf("exam-1", "exam-2"), exams.map { it.id })
    }

    @Test
    fun `a null roster is an empty list rather than a crash`() {
        assertEquals(emptyList<Any>(), ExamMappers.toDomainList(null))
    }

    @Test
    fun `a blank title and missing people read as placeholders, never as empty strings`() {
        val exam = ExamMappers.toDomainList(
            listOf(examMeItemDto(title = "   ", subject = ExamSubjectDto(name = " "), owner = null)),
        ).single()

        assertEquals("(Tanpa judul)", exam.title)
        assertEquals("-", exam.subjectName)
        assertEquals("-", exam.ownerName)
    }

    @Test
    fun `the counts a card renders default rather than arriving null`() {
        val exam = ExamMappers.toDomainList(
            listOf(examMeItemDto(questionCount = null, showResults = null, isScheduled = null, durationMinutes = null)),
        ).single()

        assertEquals(0, exam.questionCount)
        assertFalse(exam.showResults)
        assertFalse(exam.isScheduled)
        // Duration is the one that stays nullable — "no time limit" is a real state, not a zero.
        assertNull(exam.durationMinutes)
    }

    // ---- the display fallbacks ----

    @Test
    fun `an unknown display status degrades to FINISHED, not to NOT_STARTED`() {
        // FINISHED is the safe end: it offers no CTA. NOT_STARTED would too, but SCHEDULED and
        // ONGOING are the ones a wrong guess would wrongly open, and FINISHED is furthest from both.
        listOf(null, "", "PUBLISHED", "not-a-status").forEach { raw ->
            val exam = ExamMappers.toDomainList(listOf(examMeItemDto(displayStatus = raw))).single()
            assertEquals(raw.toString(), ExamDisplayStatus.FINISHED, exam.displayStatus)
        }
    }

    @Test
    fun `every known display status is still read as itself`() {
        ExamDisplayStatus.entries.forEach { status ->
            val exam = ExamMappers.toDomainList(listOf(examMeItemDto(displayStatus = status.name))).single()
            assertEquals(status, exam.displayStatus)
        }
    }

    // ---- the attempt-status fallback, which is not a fallback ----

    @Test
    fun `an unrecognised attempt status drops the whole start payload`() {
        listOf(null, "", "ABANDONED").forEach { raw ->
            assertNull(raw.toString(), ExamMappers.toAttemptStartOrNull(examAttemptDto(status = raw)))
        }
    }

    @Test
    fun `an unrecognised attempt status drops the whole attempt payload`() {
        assertNull(ExamMappers.toAttemptDetailOrNull(examAttemptDetailDto(status = "ABANDONED")))
    }

    @Test
    fun `an unrecognised attempt status drops the whole submit payload`() {
        assertNull(ExamMappers.toSubmitResultOrNull(examAttemptDetailDto(status = null)))
    }

    @Test
    fun `an unrecognised attempt status drops the roster row's attempt summary but keeps the exam`() {
        // The one place the null does *not* propagate outward: the exam still renders, it just shows
        // no attempt of the student's own.
        val exam = ExamMappers.toDomainList(
            listOf(examMeItemDto(attempt = examAttemptSummaryDto(status = "ABANDONED"))),
        ).single()

        assertEquals("exam-1", exam.id)
        assertNull(exam.attempt)
    }

    @Test
    fun `a start payload missing its id or examId is dropped`() {
        assertNull(ExamMappers.toAttemptStartOrNull(examAttemptDto(id = null)))
        assertNull(ExamMappers.toAttemptStartOrNull(examAttemptDto(examId = null)))
    }

    @Test
    fun `every known attempt status is still read as itself`() {
        ExamAttemptStatus.entries.forEach { status ->
            val start = ExamMappers.toAttemptStartOrNull(examAttemptDto(status = status.name))!!
            assertEquals(status, start.status)
        }
    }

    // ---- parseDateTime ----

    @Test
    fun `a zulu stamp is converted into the device's own zone`() {
        val exam = ExamMappers.toDomainList(listOf(examMeItemDto(openAt = "2026-07-21T08:00:00Z"))).single()

        // WITA is UTC+8, so 08:00Z is 16:00 on the student's screen.
        assertEquals(LocalDateTime.of(2026, 7, 21, 16, 0), exam.openAt)
    }

    @Test
    fun `an offset stamp is converted by instant, not by wall clock`() {
        val exam = ExamMappers.toDomainList(listOf(examMeItemDto(openAt = "2026-07-21T08:00:00+07:00"))).single()

        assertEquals(LocalDateTime.of(2026, 7, 21, 9, 0), exam.openAt)
    }

    @Test
    fun `a stamp already in the device's own offset comes back unmoved`() {
        val exam = ExamMappers.toDomainList(listOf(examMeItemDto(openAt = "2026-07-21T08:00:00+08:00"))).single()

        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0), exam.openAt)
    }

    @Test
    fun `a bare local stamp is taken as-is, with no zone conversion at all`() {
        val exam = ExamMappers.toDomainList(listOf(examMeItemDto(openAt = "2026-07-21T08:00:00"))).single()

        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0), exam.openAt)
    }

    @Test
    fun `sixteen characters is the shortest stamp worth trying`() {
        // "2026-07-21T08:00" is exactly 16 and parses; one character less is not a date at all.
        val parsed = ExamMappers.toDomainList(listOf(examMeItemDto(openAt = "2026-07-21T08:00"))).single()
        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0), parsed.openAt)

        val tooShort = ExamMappers.toDomainList(listOf(examMeItemDto(openAt = "2026-07-21T08:0"))).single()
        assertNull(tooShort.openAt)
    }

    @Test
    fun `surrounding whitespace does not stop a stamp from parsing`() {
        val exam = ExamMappers.toDomainList(listOf(examMeItemDto(openAt = "  2026-07-21T08:00:00  "))).single()

        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0), exam.openAt)
    }

    @Test
    fun `sub-second precision is truncated rather than refused`() {
        // The offset parse handles this one; the 19-character fallback is what catches a local stamp
        // carrying millis, which OffsetDateTime cannot read.
        val withOffset = ExamMappers.toDomainList(
            listOf(examMeItemDto(openAt = "2026-07-21T08:00:00.123456789+08:00")),
        ).single()
        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0, 0, 123_456_789), withOffset.openAt)

        val localWithMillis = ExamMappers.toDomainList(
            listOf(examMeItemDto(openAt = "2026-07-21T08:00:00.123")),
        ).single()
        assertEquals(LocalDateTime.of(2026, 7, 21, 8, 0), localWithMillis.openAt)
    }

    @Test
    fun `an unparseable stamp is null rather than an exception`() {
        listOf(null, "", "tanggal tidak diketahui", "2026-13-45T99:99:99Z").forEach { raw ->
            val exam = ExamMappers.toDomainList(listOf(examMeItemDto(openAt = raw, dueAt = raw))).single()
            assertNull(raw.toString(), exam.openAt)
            assertNull(raw.toString(), exam.dueAt)
        }
    }

    @Test
    fun `every date-bearing mapper goes through the same conversion`() {
        val start = ExamMappers.toAttemptStartOrNull(
            examAttemptDto(startedAt = "2026-07-21T08:00:00Z", deadline = "2026-07-21T10:00:00Z"),
        )!!
        assertEquals(LocalDateTime.of(2026, 7, 21, 16, 0), start.startedAt)
        assertEquals(LocalDateTime.of(2026, 7, 21, 18, 0), start.deadline)

        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(deadline = "2026-07-21T10:00:00Z"),
        )!!
        assertEquals(LocalDateTime.of(2026, 7, 21, 18, 0), attempt.deadline)

        val summary = ExamMappers.toDomainList(
            listOf(
                examMeItemDto(
                    attempt = examAttemptSummaryDto(status = "SUBMITTED", submittedAt = "2026-07-21T09:30:00Z"),
                ),
            ),
        ).single().attempt!!
        assertEquals(LocalDateTime.of(2026, 7, 21, 17, 30), summary.submittedAt)

        val detail = ExamMappers.toExamDetailOrNull(examDetailDto(dueAt = "2026-07-21T10:00:00Z"))!!
        assertEquals(LocalDateTime.of(2026, 7, 21, 18, 0), detail.dueAt)
    }

    @Test
    fun `the proof fields of an attempt are mapped through the same conversion`() {
        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(
                participant = ExamAttemptParticipantDto(userId = "u-1", name = "Siti Aminah", nisn = "0012345678"),
                startedAt = "2026-07-21T08:00:00Z",
                submittedAt = "2026-07-21T09:30:00Z",
            ),
        )!!
        assertEquals("Siti Aminah", attempt.participantName)
        assertEquals("0012345678", attempt.participantNisn)
        assertEquals(LocalDateTime.of(2026, 7, 21, 16, 0), attempt.startedAt)
        assertEquals(LocalDateTime.of(2026, 7, 21, 17, 30), attempt.submittedAt)
    }

    @Test
    fun `a missing or blank participant and a missing submit time map to null`() {
        val none = ExamMappers.toAttemptDetailOrNull(examAttemptDetailDto(startedAt = "2026-07-21T08:00:00Z"))!!
        assertNull(none.participantName)
        assertNull(none.participantNisn)
        assertNull(none.submittedAt)

        val blank = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(participant = ExamAttemptParticipantDto(name = "  ", nisn = "")),
        )!!
        assertNull(blank.participantName)
        assertNull(blank.participantNisn)
    }

    // ---- toExamDetailOrNull ----

    @Test
    fun `an exam detail with no id is dropped`() {
        assertNull(ExamMappers.toExamDetailOrNull(examDetailDto(id = null)))
    }

    @Test
    fun `every exam-detail flag the lockdown hangs off defaults to its safest value`() {
        val detail = ExamMappers.toExamDetailOrNull(
            ExamDetailDtoWithNulls,
        )!!

        assertEquals("(Tanpa judul)", detail.title)
        assertEquals("-", detail.subjectName)
        assertEquals("-", detail.ownerName)
        assertNull(detail.description)
        assertEquals(ExamDisplayStatus.FINISHED, detail.displayStatus)
        assertFalse(detail.requiresPasscode)
        assertFalse(detail.requireLocation)
        assertFalse(detail.enforceIntegrity)
        assertFalse(detail.showResults)
        assertFalse(detail.showPoints)
        assertFalse(detail.isScheduled)
        assertEquals(0, detail.questionCount)
        assertEquals(0, detail.appSwitchLimit)
    }

    @Test
    fun `a blank description reads as none written rather than as an empty paragraph`() {
        assertNull(ExamMappers.toExamDetailOrNull(examDetailDto(description = "   "))!!.description)
    }

    // ---- toAttemptDetailOrNull ----

    @Test
    fun `a question the shared mapper refuses is dropped from the attempt`() {
        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(
                questions = listOf(
                    questionDto(id = "q-1"),
                    questionDto(id = null),
                    questionDto(id = "q-blank-text", text = "  "),
                    questionDto(id = "q-unknown-type", type = "RIDDLE"),
                    questionDto(id = "q-2"),
                ),
            ),
        )!!

        assertEquals(listOf("q-1", "q-2"), attempt.questions.map { it.id })
    }

    @Test
    fun `an answer for a question that isn't in this attempt is dropped from answers`() {
        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(
                questions = listOf(questionDto(id = "q-1")),
                answers = listOf(
                    examAnswerDto(examQuestionId = "q-1"),
                    examAnswerDto(examQuestionId = "q-gone"),
                    examAnswerDto(examQuestionId = null),
                ),
            ),
        )!!

        assertEquals(setOf("q-1"), attempt.answers.keys)
    }

    /**
     * The asymmetry worth pinning: `answers` is filtered against `questions`, `answerGrading` is
     * not. That is deliberate — the runner's edit state may only hold answers to questions it can
     * render, while the result screen reads grading by id and simply never asks for one it has no
     * question for. It does mean a stale row survives in one map and not the other.
     */
    @Test
    fun `grading is kept for an answer whose question is gone, unlike the answer itself`() {
        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(
                questions = listOf(questionDto(id = "q-1")),
                answers = listOf(
                    examAnswerDto(examQuestionId = "q-1", isCorrect = true, earnedPoints = 10),
                    examAnswerDto(examQuestionId = "q-gone", isCorrect = false, earnedPoints = 0),
                ),
            ),
        )!!

        assertEquals(setOf("q-1"), attempt.answers.keys)
        assertEquals(setOf("q-1", "q-gone"), attempt.answerGrading.keys)
    }

    @Test
    fun `an answer with no saved response is dropped from answers but still carries its grading`() {
        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(
                questions = listOf(questionDto(id = "q-1")),
                answers = listOf(examAnswerDto(examQuestionId = "q-1", response = null, isCorrect = false)),
            ),
        )!!

        assertTrue(attempt.answers.isEmpty())
        assertEquals(false, attempt.answerGrading.getValue("q-1").isCorrect)
    }

    @Test
    fun `blank feedback reads as no feedback`() {
        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(
                answers = listOf(examAnswerDto(examQuestionId = "q-1", feedback = "   ")),
            ),
        )!!

        assertNull(attempt.answerGrading.getValue("q-1").feedback)
    }

    @Test
    fun `a saved response is read against its own question's type`() {
        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(
                questions = listOf(questionDto(id = "q-1"), orderingQuestionDto(), fillBlankQuestionDto()),
                answers = listOf(
                    examAnswerDto(
                        examQuestionId = "q-1",
                        response = AnswerResponseDto(selected = JsonPrimitive("opt-b")),
                    ),
                    examAnswerDto(
                        examQuestionId = "q-order",
                        response = AnswerResponseDto(order = listOf("item-3", "item-1", "item-2")),
                    ),
                ),
            ),
        )!!

        assertEquals(AnswerResponse.SingleChoice("opt-b"), attempt.answers["q-1"])
        assertEquals(AnswerResponse.Ordering(listOf("item-3", "item-1", "item-2")), attempt.answers["q-order"])
        // The FILL_BLANK question was sent with no answer at all — it simply has no entry yet.
        assertFalse(attempt.answers.containsKey("q-blank"))
        assertEquals(QuestionType.FILL_BLANK, attempt.questions.single { it.id == "q-blank" }.type)
    }

    @Test
    fun `an attempt with no id or examId is dropped`() {
        assertNull(ExamMappers.toAttemptDetailOrNull(examAttemptDetailDto(id = null)))
        assertNull(ExamMappers.toAttemptDetailOrNull(examAttemptDetailDto(examId = null)))
    }

    @Test
    fun `an attempt carrying no questions or answers is still a valid attempt`() {
        val attempt = ExamMappers.toAttemptDetailOrNull(
            examAttemptDetailDto(questions = null, answers = null, appSwitchCount = null),
        )!!

        assertTrue(attempt.questions.isEmpty())
        assertTrue(attempt.answers.isEmpty())
        assertTrue(attempt.answerGrading.isEmpty())
        assertEquals(0, attempt.appSwitchCount)
    }

    // ---- the small ones ----

    @Test
    fun `an app-switch result with no count is dropped outright`() {
        assertNull(ExamMappers.toAppSwitchResultOrNull(ExamAppSwitchResultDto(appSwitchCount = null)))
    }

    @Test
    fun `an app-switch result defaults its warnings and its lock, but never its count`() {
        val result = ExamMappers.toAppSwitchResultOrNull(
            ExamAppSwitchResultDto(appSwitchCount = 2, remainingWarnings = null, locked = null),
        )!!

        assertEquals(2, result.appSwitchCount)
        assertEquals(0, result.remainingWarnings)
        assertFalse(result.locked)
    }

    @Test
    fun `an integrity violation result insists on nothing`() {
        // Unlike the app-switch result: the report is fire-and-forget, and `recorded: false`
        // (enforceIntegrity off) is a legitimate reply that carries no count.
        val empty = ExamMappers.toIntegrityViolationResult(
            integrityViolationResultDto(recorded = null, violationCount = null),
        )
        assertFalse(empty.recorded)
        assertEquals(0, empty.violationCount)

        val recorded = ExamMappers.toIntegrityViolationResult(integrityViolationResultDto(violationCount = 3))
        assertTrue(recorded.recorded)
        assertEquals(3, recorded.violationCount)
    }

    private companion object {
        /** Every optional field absent — the payload a server stripped down to its id. */
        val ExamDetailDtoWithNulls = examDetailDto(
            title = null,
            subject = ExamSubjectDto(id = null, name = null),
            owner = ExamOwnerDto(id = null, name = null),
            displayStatus = null,
            description = null,
            isScheduled = null,
            openAt = null,
            dueAt = null,
            durationMinutes = null,
            questionCount = null,
            questionLimit = null,
            passingScore = null,
            showResults = null,
            showPoints = null,
            requiresPasscode = null,
            requireLocation = null,
            enforceIntegrity = null,
            appSwitchLimit = null,
        )
    }
}
