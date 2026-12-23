package com.android.feature.lms.data.repository

import com.android.core.common.Resource
import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.data.dto.QuestionDto
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.QuizAnswerDto
import com.android.feature.lms.data.remote.dto.QuizAutosaveRequestDto
import com.android.feature.lms.quizAttemptDetailDto
import com.android.feature.lms.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

/** An essay in a quiz is HTML on the server (SG-754): what an autosave stores and what reopening the attempt shows. */
class LmsQuizEssayTest {

    private val api = mockk<LmsApiService>()
    private val repository = LmsRepositoryImpl(api, mockk(), deviceId = { null })

    @Before
    fun setUp() = silenceAndroidLog()

    @Test
    fun `an essay with a less-than sign is stored whole and reopens as typed`() = runTest {
        val typed = "Jika a<b maka hasilnya positif\nJadi b>a & c"

        val stored = save(AnswerResponse.Essay(typed))

        assertEquals("<p>Jika a&lt;b maka hasilnya positif</p><p>Jadi b&gt;a &amp; c</p>", stored)
        assertEquals(typed, reopen(stored).text)
    }

    @Test
    fun `flagging a question leaves its essay from web as it was`() = runTest {
        val web = "<p>Hasil <strong>tebal</strong></p><ul><li><p>satu</p></li></ul>"
        val essay = reopen(web)

        assertEquals("Hasil tebal\n- satu", essay.text)
        assertEquals(web, save(essay, flagged = setOf("q-1")))
    }

    private suspend fun save(essay: AnswerResponse.Essay, flagged: Set<String> = emptySet()): String {
        val body = slot<QuizAutosaveRequestDto>()
        coEvery { api.saveQuizAnswers("attempt-1", capture(body), any()) } returns Response.success(LmsObjectResponse())

        val result = repository.saveQuizAnswers("attempt-1", mapOf("q-1" to essay), flagged, singleDevice = false)

        assertTrue(result is Resource.Success)
        return body.captured.answers.single().response.text!!
    }

    private suspend fun reopen(stored: String): AnswerResponse.Essay {
        val attempt = quizAttemptDetailDto().copy(
            questions = listOf(QuestionDto(id = "q-1", order = 1, type = "ESSAY", text = "<p>Jelaskan</p>")),
            answers = listOf(QuizAnswerDto(quizQuestionId = "q-1", response = AnswerResponseDto(text = stored))),
        )
        coEvery { api.getQuizAttempt("attempt-1", any()) } returns Response.success(LmsObjectResponse(result = attempt))

        return repository.getQuizAttempt("attempt-1").last().data!!.answers.getValue("q-1") as AnswerResponse.Essay
    }
}
