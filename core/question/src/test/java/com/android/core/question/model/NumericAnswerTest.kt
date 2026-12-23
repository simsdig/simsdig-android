package com.android.core.question.model

import com.android.core.question.data.QuestionMappers
import com.android.core.question.data.dto.AnswerResponseDto
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A numeric answer from the keys to the server and back (SG-755). */
class NumericAnswerTest {

    private val gson = Gson()
    private val question = Question(id = "q-1", order = 1, type = QuestionType.NUMERIC, text = "Berapa?")

    @Test
    fun `the number sent is the number on screen`() {
        val sentFor = mapOf(
            "1000" to 1000.0, "12.5" to 12.5, "12,5" to 12.5, "1.6" to 1.6, "0.00025" to 0.00025, "007" to 7.0,
            "-0.5" to -0.5, "-0,5" to -0.5, "+7" to 7.0, ".5" to 0.5, "5," to 5.0, " 5 " to 5.0, "1e5" to 100000.0,
            "1.000" to 1.0, "1,000" to 1.0, "0.125" to 0.125,
            "1.250.000" to 1250000.0, "1,250,000" to 1250000.0, "-1.250.000" to -1250000.0,
            "1.250.000,5" to 1250000.5, "1,250,000.5" to 1250000.5, "1.250,5" to 1250.5, "1,250.5" to 1250.5,
        )

        sentFor.forEach { (typed, number) ->
            assertEquals(typed, number, sentNumber(typed)!!, 0.0)
            assertTrue(typed, AnswerResponse.Numeric(typed).isAnswered(question))
            assertFalse(typed, NumericText.isNotANumber(typed))
        }
    }

    @Test
    fun `text that is no number sends nothing, counts as not answered and is marked`() {
        val texts = listOf(
            "5 cm", "1/2", "1 250 000", "12.50.000", "1.2.3", "1250.000.000", "0.250.000", "1.250.0000", "--5", "5-",
            "NaN", "Infinity", "0x1p3", "1d", "1e400", "-1e400",
        )

        texts.forEach { typed ->
            assertNull(typed, sentNumber(typed))
            assertFalse(typed, AnswerResponse.Numeric(typed).isAnswered(question))
            assertTrue(typed, NumericText.isNotANumber(typed))
        }
    }

    @Test
    fun `no key on the way to a number, or back from it, is marked or read as another number`() {
        assertKeys("1.250.000", 1.0, 1.0, 1.2, 1.25, 1.25, null, null, null, 1250000.0)
        assertKeys("-0.5", null, 0.0, 0.0, -0.5)
        assertKeys("0,00025", 0.0, 0.0, 0.0, 0.0, 0.0, 0.0002, 0.00025)
        assertKeys("1.6", 1.0, 1.0, 1.6)
        assertKeys("1e-3", 1.0, null, null, 0.001)
    }

    @Test
    fun `a saved number opens again as the same number, without an exponent`() {
        val shownFor = mapOf(
            "1.250.000" to "1250000", "12,5" to "12.5", "0.00025" to "0.00025", "0.00001" to "0.00001",
            "-0.5" to "-0.5", "1000" to "1000", "0" to "0", "12345678901234567890" to "12345678901234567000",
        )

        shownFor.forEach { (typed, shown) ->
            val reopened = reopen(sentJson(typed))
            assertEquals(shown, reopened.text)
            assertEquals(typed, AnswerResponse.Numeric(typed).value, reopened.value)
        }
        assertEquals("", reopen(sentJson("")).text)
        assertEquals("", reopen(sentJson("5 cm")).text)
    }

    @Test
    fun `the reading is told only where a separator can be taken for the other kind`() {
        val told = mapOf(
            "1.000" to "1", "1.250" to "1,25", "0.125" to "0,125", "1.250.000" to "1250000", "1,250.5" to "1250,5",
        )

        told.forEach { (typed, reading) -> assertEquals(typed, reading, NumericText.ambiguousReading(typed)) }
        listOf("", "1000", "12.5", "12,50", "0.0002", "3,125", "1.250.", "5 cm").forEach { typed ->
            assertNull(typed, NumericText.ambiguousReading(typed))
        }
    }

    /** What is sent after every key of [typed], and again on deleting back to the first. */
    private fun assertKeys(typed: String, vararg numbers: Double?) {
        val steps = numbers.withIndex().toList()
        for ((index, number) in steps + steps.reversed()) {
            val text = typed.take(index + 1)
            assertEquals(text, number, AnswerResponse.Numeric(text).value?.let { it + 0.0 })
            assertFalse(text, NumericText.isNotANumber(text))
        }
    }

    private fun sentJson(typed: String): String =
        gson.toJson(QuestionMappers.toAnswerResponseDto(AnswerResponse.Numeric(typed)))

    private fun sentNumber(typed: String): Double? =
        gson.fromJson(sentJson(typed), AnswerResponseDto::class.java).value?.asDouble

    private fun reopen(json: String): AnswerResponse.Numeric = QuestionMappers.toAnswerResponse(
        QuestionType.NUMERIC,
        gson.fromJson(json, AnswerResponseDto::class.java),
    ) as AnswerResponse.Numeric
}
