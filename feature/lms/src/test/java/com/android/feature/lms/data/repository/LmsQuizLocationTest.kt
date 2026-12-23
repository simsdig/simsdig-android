package com.android.feature.lms.data.repository

import com.android.core.assessment.location.AssessmentLocation
import com.android.core.common.Resource
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
import com.android.feature.lms.data.remote.dto.QuizAttemptLocationRequestDto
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
import io.mockk.slot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/**
 * A quiz that requires a position ("Wajib lokasi", SG-733): which start carries one, that none goes without it, and
 * that a quiz with the setting off never asks the phone where it is.
 */
class LmsQuizLocationTest {

    private val api = mockk<LmsApiService>()
    private var phoneId: String? = "phone-a"
    private var position: AssessmentLocation? = AssessmentLocation(-0.5, 117.1)
    private var lookups = 0
    private var askedFresh: Boolean? = null
    private val repository = LmsRepositoryImpl(
        api,
        mockk(),
        deviceId = { phoneId },
        startLocation = { refreshMock -> lookups++; askedFresh = refreshMock; position },
    )

    @Before
    fun setUp() = silenceAndroidLog()

    @Test
    fun `a start of a quiz that requires it carries the position`() = runTest {
        givenQuiz(requireLocation = true)
        val body = slot<QuizStartRequestDto>()
        coEvery { api.startQuizAttempt("quiz-1", capture(body)) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1", "ABCDEF").last() is Resource.Success)

        assertEquals(QuizStartRequestDto(passcode = "ABCDEF", latitude = -0.5, longitude = 117.1), body.captured)
    }

    @Test
    fun `without a fix no start is sent`() = runTest {
        position = null
        givenQuiz(requireLocation = true)

        val refusal = repository.startOrResumeQuizAttempt("quiz-1").refusal()

        assertEquals(LmsErrors.LOCATION_UNAVAILABLE, refusal.message)
        assertTrue(LmsErrors.isLocationNeeded(refusal.code))
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    @Test
    fun `with the setting off, or unknown to the server, the phone is not asked and nothing is sent`() = runTest {
        for (setting in listOf(false, null)) {
            givenQuiz(requireLocation = setting)
            val body = slot<QuizStartRequestDto>()
            coEvery { api.startQuizAttempt("quiz-1", capture(body)) } returns attempt()

            assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

            assertEquals(QuizStartRequestDto(), body.captured)
        }
        assertEquals(0, lookups)
    }

    /** Core gates the start only, and a phone without a fix must not lose its own live attempt. */
    @Test
    fun `a resume opens the attempt without waiting for a fix`() = runTest {
        position = null
        givenQuiz(requireLocation = true, live = true)
        coEvery { api.getQuizAttempt("attempt-9", any()) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

        assertEquals(0, lookups)
    }

    @Test
    fun `a phone that cannot keep its id is told before the wait for a fix`() = runTest {
        phoneId = null
        givenQuiz(requireLocation = true, singleDevice = true)

        assertEquals(LmsErrors.DEVICE_ID_UNAVAILABLE, repository.startOrResumeQuizAttempt("quiz-1").refusal().message)

        assertEquals(0, lookups)
    }

    /** The setting went on between the read and the start. Core's own sentence would send the student to the browser. */
    @Test
    fun `the server's refusal says what to allow, on a start and on a resume, and is no device refusal`() = runTest {
        val envelope = errorEnvelope(code = "E-370040", message = "Buka lewat browser")
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns errorResponse(400, envelope)
        coEvery { api.getQuizAttempt("attempt-9", any()) } returns errorResponse(400, envelope)

        for (live in listOf(false, true)) {
            givenQuiz(requireLocation = false, live = live)
            val refusal = repository.startOrResumeQuizAttempt("quiz-1").refusal()

            assertEquals("${LmsErrors.QUIZ_LOCATION_REQUIRED} (E-370040)", refusal.message)
            assertTrue(LmsErrors.isLocationNeeded(refusal.code))
            assertFalse(LmsErrors.isDeviceRefusal(refusal.code))
        }
    }

    @Test
    fun `a report names the phone, and one that fails is an error and is not sent again`() = runTest {
        val body = QuizAttemptLocationRequestDto(-0.5, 117.1)
        coEvery { api.reportQuizLocation("attempt-1", body, "phone-a") } returns Response.success(Unit)
        assertTrue(repository.reportQuizLocation("attempt-1", -0.5, 117.1) is Resource.Success)

        coEvery { api.reportQuizLocation("attempt-2", any(), any()) } returns
            errorResponse(409, errorEnvelope(code = "E-370037", message = "Perangkat lain"))
        assertTrue(repository.reportQuizLocation("attempt-2", -0.5, 117.1) is Resource.Error)

        coEvery { api.reportQuizLocation("attempt-3", any(), any()) } throws IOException("offline")
        assertTrue(repository.reportQuizLocation("attempt-3", -0.5, 117.1) is Resource.Error)

        coVerify(exactly = 3) { api.reportQuizLocation(any(), any(), any()) }
    }

    // ---- a fake position on a strict quiz (SG-751) ----

    @Test
    fun `a strict quiz sends no start with a fake position`() = runTest {
        position = AssessmentLocation(-0.5, 117.1, isMock = true)
        givenQuiz(requireLocation = true, enforceIntegrity = true)

        val refusal = repository.startOrResumeQuizAttempt("quiz-1").refusal()

        assertEquals(LmsErrors.FAKE_LOCATION, refusal.message)
        assertNull(refusal.code)
        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    @Test
    fun `a strict quiz starts with a real position, and asks for a fake one to be read again`() = runTest {
        givenQuiz(requireLocation = true, enforceIntegrity = true)
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

        assertEquals(true, askedFresh)
    }

    @Test
    fun `without strict mode a fake position is sent as before`() = runTest {
        position = AssessmentLocation(-0.5, 117.1, isMock = true)
        for (setting in listOf(false, null)) {
            givenQuiz(requireLocation = true, enforceIntegrity = setting)
            val body = slot<QuizStartRequestDto>()
            coEvery { api.startQuizAttempt("quiz-1", capture(body)) } returns attempt()

            assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

            assertEquals(false, askedFresh)
            assertEquals(QuizStartRequestDto(latitude = -0.5, longitude = 117.1), body.captured)
        }
    }

    @Test
    fun `strict mode without a required location never asks the phone`() = runTest {
        givenQuiz(requireLocation = false, enforceIntegrity = true)
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

        assertEquals(0, lookups)
    }

    @Test
    fun `a resume of a strict quiz is not held back by a fake position`() = runTest {
        position = AssessmentLocation(-0.5, 117.1, isMock = true)
        givenQuiz(requireLocation = true, enforceIntegrity = true, live = true)
        coEvery { api.getQuizAttempt("attempt-9", any()) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

        assertEquals(0, lookups)
    }

    private fun givenQuiz(
        requireLocation: Boolean?,
        live: Boolean = false,
        singleDevice: Boolean = false,
        enforceIntegrity: Boolean? = null,
    ) {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(
                    requireLocation = requireLocation,
                    singleDevice = singleDevice,
                    enforceIntegrity = enforceIntegrity,
                    myLastAttempt = if (live) QuizLastAttemptDto(id = "attempt-9", status = "IN_PROGRESS") else null,
                ),
            ),
        )
    }

    private fun attempt() = Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

    private suspend fun <T> Flow<Resource<T>>.refusal() = last() as Resource.Error<T>
}
