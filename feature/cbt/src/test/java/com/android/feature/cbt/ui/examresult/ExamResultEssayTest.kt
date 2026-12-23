package com.android.feature.cbt.ui.examresult

import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Test

/** The essay reaches the result page as plain text (SG-754), so a `<` in it is not the start of a tag. */
class ExamResultEssayTest {

    private val question = Question(id = "q-1", order = 1, type = QuestionType.ESSAY, text = "Jelaskan")

    @Test
    fun `an essay is shown whole, with its line breaks`() {
        val typed = "Jika a<b dan c>d\n\nmaka hasilnya positif"

        assertEquals(typed, describeAnswer(question, AnswerResponse.Essay(typed)))
    }

    @Test
    fun `an essay of empty lines only counts as not answered`() {
        val blank = AnswerResponse.Essay("\n \n", storedHtml = "<p></p><p> </p><p></p>")

        assertEquals("Tidak dijawab", describeAnswer(question, blank))
    }
}
