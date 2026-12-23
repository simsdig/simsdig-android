package com.android.feature.cbt.ui.examresult

import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Test

/** The result page shows a numeric answer as the student saw it (SG-755), not as 2.5E-4. */
class ExamResultNumericTest {

    private val question = Question(id = "q-1", order = 1, type = QuestionType.NUMERIC, text = "Berapa?")

    @Test
    fun `a number is shown without an exponent, with its unit`() {
        val answer = AnswerResponse.Numeric("0.00025")

        assertEquals("0.00025", describeAnswer(question, answer))
        assertEquals("0.00025 kg", describeAnswer(question.copy(numericUnit = "kg"), answer))
    }

    @Test
    fun `no number is not answered, unit or not`() {
        assertEquals("Tidak dijawab", describeAnswer(question.copy(numericUnit = "kg"), AnswerResponse.Numeric("")))
    }
}
