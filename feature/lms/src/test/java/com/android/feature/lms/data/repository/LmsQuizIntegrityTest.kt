package com.android.feature.lms.data.repository

import com.android.core.assessment.location.AssessmentLocation
import com.android.core.common.Resource
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.QuizAttemptDetailDto
import com.android.feature.lms.data.remote.dto.QuizLastAttemptDto
import com.android.feature.lms.data.remote.dto.QuizStartRequestDto
import com.android.feature.lms.errorEnvelope
import com.android.feature.lms.errorResponse
import com.android.feature.lms.quizAttemptDetailDto
import com.android.feature.lms.quizDto
import com.android.feature.lms.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

/**
 * The Play Integrity token of a quiz that enforces integrity (SG-735): which start carries one, that none is ever
 * required, and the single retry of a token Core rejects.
 */
class LmsQuizIntegrityTest {

    private val api = mockk<LmsApiService>()
    private var phoneId: String? = "phone-a"
    private var position: AssessmentLocation? = AssessmentLocation(-0.5, 117.1)
    private var lookups = 0
    private val tokens = ArrayDeque(listOf("stale", "fresh"))
    private val hashSources = mutableListOf<String>()
    private val sent = mutableListOf<QuizStartRequestDto>()
    private val repository = LmsRepositoryImpl(
        api,
        mockk(),
        deviceId = { phoneId },
        integrityToken = { hashSources += it; tokens.removeFirstOrNull() },
        startLocation = { lookups++; position },
    )

    @Before
    fun setUp() = silenceAndroidLog()

    @Test
    fun `a start of a quiz that enforces integrity carries the token, bound to the quiz and the phone`() = runTest {
        givenQuiz()
        givenStarts(attempt())

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1", "ABCDEF").last() is Resource.Success)

        assertEquals(listOf(QuizStartRequestDto(passcode = "ABCDEF", integrityToken = "stale")), sent)
        assertEquals(listOf("quiz-1:phone-a"), hashSources)
    }

    @Test
    fun `with the setting off, or unknown to the server, no token is asked for or sent`() = runTest {
        givenStarts(attempt(), attempt())
        for (setting in listOf(false, null)) {
            givenQuiz(enforceIntegrity = setting)

            assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)
        }

        assertEquals(listOf(QuizStartRequestDto(), QuizStartRequestDto()), sent)
        assertTrue(hashSources.isEmpty())
    }

    @Test
    fun `without a token the start is still sent`() = runTest {
        phoneId = null
        tokens.clear()
        givenQuiz()
        givenStarts(attempt())

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

        assertEquals(listOf(QuizStartRequestDto()), sent)
    }

    @Test
    fun `a stale token is retried once with a fresh one, with the same code and position`() = runTest {
        givenQuiz(requireLocation = true)
        givenStarts(refused(400, "E-370043"), attempt())

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1", "ABCDEF").last() is Resource.Success)

        val first = QuizStartRequestDto(
            passcode = "ABCDEF",
            latitude = -0.5,
            longitude = 117.1,
            integrityToken = "stale",
        )
        assertEquals(listOf(first, first.copy(integrityToken = "fresh")), sent)
        assertEquals(1, lookups)
    }

    @Test
    fun `a second stale token shows the refusal and is not sent a third time`() = runTest {
        givenQuiz()
        givenStarts(refused(400, "E-370043"), refused(400, "E-370043"))

        val refusal = repository.startOrResumeQuizAttempt("quiz-1").refusal()

        assertEquals("${LmsErrors.QUIZ_INTEGRITY_TOKEN_INVALID} (E-370043)", refusal.message)
        assertEquals(2, sent.size)
    }

    @Test
    fun `an emulator and an untrusted device are refused in words, without a retry`() = runTest {
        val refusals = mapOf(
            "E-370041" to LmsErrors.QUIZ_INTEGRITY_EMULATOR,
            "E-370042" to LmsErrors.QUIZ_INTEGRITY_DEVICE_UNTRUSTED,
        )
        for ((code, text) in refusals) {
            sent.clear()
            givenQuiz()
            givenStarts(refused(403, code))

            val refusal = repository.startOrResumeQuizAttempt("quiz-1").refusal()

            assertEquals("$text ($code)", refusal.message)
            assertEquals(1, sent.size)
            assertFalse(LmsErrors.isDeviceRefusal(refusal.code))
            assertFalse(LmsErrors.isLocationNeeded(refusal.code))
        }
    }

    @Test
    fun `another refusal keeps the server's own message and is not retried`() = runTest {
        givenQuiz()
        givenStarts(refused(400, "E-370025", "Kode akses salah"))

        val refusal = repository.startOrResumeQuizAttempt("quiz-1", "WRONG1").refusal()

        assertEquals("Kode akses salah (quiz/start E-370025 400)", refusal.message)
        assertEquals(1, sent.size)
    }

    @Test
    fun `a resume asks for no token`() = runTest {
        givenQuiz(live = true)
        coEvery { api.getQuizAttempt("attempt-9", any()) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

        assertTrue(hashSources.isEmpty())
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    @Test
    fun `no token is spent when there is no position`() = runTest {
        position = null
        givenQuiz(requireLocation = true)

        repository.startOrResumeQuizAttempt("quiz-1").refusal()

        assertTrue(hashSources.isEmpty())
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    private fun givenQuiz(
        enforceIntegrity: Boolean? = true,
        requireLocation: Boolean? = null,
        live: Boolean = false,
    ) {
        val quiz = quizDto(
            requireLocation = requireLocation,
            myLastAttempt = if (live) QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS") else null,
        ).copy(enforceIntegrity = enforceIntegrity)
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(LmsObjectResponse(result = quiz))
    }

    private fun givenStarts(vararg answers: Response<LmsObjectResponse<QuizAttemptDetailDto>>) {
        val queue = ArrayDeque(answers.toList())
        coEvery { api.startQuizAttempt("quiz-1", capture(sent)) } answers { queue.removeFirst() }
    }

    private fun attempt() = Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

    private fun refused(httpCode: Int, code: String, message: String = "Ditolak") =
        errorResponse<LmsObjectResponse<QuizAttemptDetailDto>>(
            httpCode,
            errorEnvelope(code = code, message = message),
        )

    private suspend fun <T> Flow<Resource<T>>.refusal() = last() as Resource.Error<T>
}
