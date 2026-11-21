package com.android.core.question.model

import com.android.core.question.data.QuestionMappers
import com.android.core.question.data.dto.AttemptAutosaveResultDto
import com.android.core.question.data.dto.QuestionDto
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Pilihan Ganda Kompleks pick limit the server sends as `correctCount` and enforces on autosave (SG-348). */
class QuestionPickLimitTest {

    private val gson = Gson()

    private fun mapped(json: String): Question = QuestionMappers.toQuestionOrNull(gson.fromJson(json, QuestionDto::class.java))!!

    @Test
    fun `correctCount on a Pilihan Ganda Kompleks question becomes its pick limit`() {
        val question = mapped(
            """
            {"id":"q-1","order":1,"type":"MULTIPLE_ANSWER","text":"Manakah yang prima?","points":2,
             "correctCount":3,
             "content":{"options":[{"id":"a","text":"2"},{"id":"b","text":"3"},{"id":"c","text":"4"},
                                   {"id":"d","text":"5"},{"id":"e","text":"6"}]}}
            """,
        )

        assertEquals(3, question.pickLimit)
    }

    @Test
    fun `a question without correctCount, or with a null one, has no limit`() {
        assertNull(mapped("""{"id":"q-1","type":"MULTIPLE_ANSWER","text":"Soal","content":{}}""").pickLimit)
        assertNull(mapped("""{"id":"q-1","type":"MULTIPLE_ANSWER","text":"Soal","correctCount":null}""").pickLimit)
    }

    @Test
    fun `a limit is read only on Pilihan Ganda Kompleks and only when positive`() {
        assertNull(mapped("""{"id":"q-1","type":"MULTIPLE_CHOICE","text":"Soal","correctCount":1}""").pickLimit)
        assertNull(mapped("""{"id":"q-1","type":"MULTIPLE_ANSWER","text":"Soal","correctCount":0}""").pickLimit)
    }

    @Test
    fun `the autosave body reads its refused ids, and an empty result refuses nothing`() {
        val refused = gson.fromJson("""{"refusedQuestionIds":["q-2"]}""", AttemptAutosaveResultDto::class.java)
        val none = gson.fromJson("""{}""", AttemptAutosaveResultDto::class.java)

        assertEquals(listOf("q-2"), refused.refusedQuestionIds)
        assertNull(none.refusedQuestionIds)
    }

    // ---- ticking ----

    private val limitedToTwo = Question(id = "q-1", order = 1, type = QuestionType.MULTIPLE_ANSWER, text = "Soal", pickLimit = 2)

    @Test
    fun `a tick under the limit is added`() {
        assertEquals(setOf("a", "b"), limitedToTwo.toggledPicks(setOf("a"), "b", checked = true))
    }

    @Test
    fun `a tick past the limit changes nothing`() {
        assertEquals(setOf("a", "b"), limitedToTwo.toggledPicks(setOf("a", "b"), "c", checked = true))
    }

    @Test
    fun `unticking always works, even on an answer stored over the limit`() {
        assertEquals(setOf("a", "b"), limitedToTwo.toggledPicks(setOf("a", "b", "c"), "c", checked = false))
    }

    @Test
    fun `without a limit every option can be ticked`() {
        val unlimited = limitedToTwo.copy(pickLimit = null)

        assertEquals(setOf("a", "b", "c"), unlimited.toggledPicks(setOf("a", "b"), "c", checked = true))
    }

    // ---- verdict ----

    @Test
    fun `an answer that is not correct but earned points is partly correct`() {
        assertEquals(AnswerVerdict.PARTIAL, AnswerGrading(isCorrect = false, earnedPoints = 1, feedback = null).verdict)
        assertEquals(AnswerVerdict.WRONG, AnswerGrading(isCorrect = false, earnedPoints = 0, feedback = null).verdict)
        assertEquals(AnswerVerdict.WRONG, AnswerGrading(isCorrect = false, earnedPoints = null, feedback = null).verdict)
        assertEquals(AnswerVerdict.CORRECT, AnswerGrading(isCorrect = true, earnedPoints = 2, feedback = null).verdict)
        assertNull(AnswerGrading(isCorrect = null, earnedPoints = 1, feedback = null).verdict)
    }

    @Test
    fun `points read x over y, or x alone when the question's points are unknown`() {
        val grading = AnswerGrading(isCorrect = false, earnedPoints = 1, feedback = null)

        assertEquals("1/2 poin", grading.pointsLabel(2))
        assertEquals("1 poin", grading.pointsLabel(null))
        assertNull(grading.copy(earnedPoints = null).pointsLabel(2))
    }

    // ---- refusal messages ----

    private val paper = listOf("q-1", "q-2", "q-3").mapIndexed { index, id ->
        Question(id = id, order = index + 1, type = QuestionType.MULTIPLE_ANSWER, text = "Soal")
    }

    @Test
    fun `the refusal names each question by its navigator number in paper order`() {
        assertEquals(
            "Jawaban soal nomor 1, 3 tidak tersimpan karena jumlah pilihannya melebihi yang diminta. " +
                "Kurangi pilihan pada soal tersebut agar jawabannya tersimpan.",
            pickLimitRefusalMessage(setOf("q-3", "q-1"), paper),
        )
        assertEquals(
            "Jawaban soal nomor 2 belum tersimpan karena pilihannya melebihi batas.",
            pickLimitUnsavedNote(setOf("q-2"), paper),
        )
    }

    @Test
    fun `an id not on the paper is still warned about, and nothing refused means no message`() {
        assertEquals(
            "Jawaban salah satu soal belum tersimpan karena pilihannya melebihi batas.",
            pickLimitUnsavedNote(setOf("q-elsewhere"), paper),
        )
        assertNull(pickLimitRefusalMessage(emptySet(), paper))
        assertNull(pickLimitUnsavedNote(emptySet(), paper))
    }
}
