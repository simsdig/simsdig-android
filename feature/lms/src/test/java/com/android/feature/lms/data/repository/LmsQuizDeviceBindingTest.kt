package com.android.feature.lms.data.repository

import com.android.core.assessment.data.dto.AppSwitchResultDto
import com.android.core.common.Resource
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.data.remote.LmsApiService
import com.android.feature.lms.data.remote.dto.LmsObjectResponse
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

/**
 * A quiz bound to one device ("Satu perangkat per siswa", SG-731): which requests name this phone, what happens
 * when it has no id to name, and which sentence each of Core's two refusals becomes.
 */
class LmsQuizDeviceBindingTest {

    private val api = mockk<LmsApiService>()
    private var phoneId: String? = PHONE
    private var idReads = 0
    private val repository = LmsRepositoryImpl(api, mockk(), deviceId = { idReads++; phoneId })

    @Before
    fun setUp() = silenceAndroidLog()

    // ---- start and resume ----

    @Test
    fun `a start on a one-device quiz carries the phone's id`() = runTest {
        givenQuiz(singleDevice = true)
        val body = slot<QuizStartRequestDto>()
        coEvery { api.startQuizAttempt("quiz-1", capture(body)) } returns attempt()

        repository.startOrResumeQuizAttempt("quiz-1", "ABCDEF").last()

        assertEquals(QuizStartRequestDto(passcode = "ABCDEF", deviceId = PHONE), body.captured)
    }

    @Test
    fun `a resume on a one-device quiz carries the same id`() = runTest {
        givenQuiz(singleDevice = true, live = true)
        coEvery { api.getQuizAttempt("attempt-9", PHONE) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

        coVerify(exactly = 1) { api.getQuizAttempt("attempt-9", PHONE) }
    }

    @Test
    fun `with the setting off neither a start nor a resume reads or sends an id`() = runTest {
        givenQuiz(singleDevice = false)
        val body = slot<QuizStartRequestDto>()
        coEvery { api.startQuizAttempt("quiz-1", capture(body)) } returns attempt()
        repository.startOrResumeQuizAttempt("quiz-1").last()
        assertNull(body.captured.deviceId)

        givenQuiz(singleDevice = false, live = true)
        coEvery { api.getQuizAttempt("attempt-9", null) } returns attempt()
        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)

        assertEquals(0, idReads)
    }

    /** Sent without one, Core would answer that the app cannot take this quiz, or that another device holds it. */
    @Test
    fun `a phone that cannot keep an id neither starts nor resumes a one-device quiz`() = runTest {
        phoneId = null
        givenQuiz(singleDevice = true)
        assertEquals(LmsErrors.DEVICE_ID_UNAVAILABLE, repository.startOrResumeQuizAttempt("quiz-1").refusal().message)

        givenQuiz(singleDevice = true, live = true)
        assertEquals(LmsErrors.DEVICE_ID_UNAVAILABLE, repository.startOrResumeQuizAttempt("quiz-1").refusal().message)

        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
        coVerify(exactly = 0) { api.getQuizAttempt(any(), any()) }
    }

    @Test
    fun `a phone that cannot keep an id still starts a quiz with the setting off`() = runTest {
        phoneId = null
        givenQuiz(singleDevice = false)
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1").last() is Resource.Success)
    }

    /** Handed in on the other device while this one showed the refusal: a new start would spend another attempt. */
    @Test
    fun `asked to reopen, a handed-in attempt is opened and never replaced by a new one`() = runTest {
        givenQuiz(singleDevice = true, lastStatus = "SUBMITTED")
        coEvery { api.getQuizAttempt("attempt-9", PHONE) } returns attempt()

        assertTrue(repository.startOrResumeQuizAttempt("quiz-1", reopenLast = true).last() is Resource.Success)

        coVerify(exactly = 0) { api.startQuizAttempt(any(), any()) }
    }

    // ---- the refusals ----

    @Test
    fun `an attempt held by another device says so on resume, with what to do`() = runTest {
        givenQuiz(singleDevice = true, live = true)
        coEvery { api.getQuizAttempt("attempt-9", PHONE) } returns boundElsewhere()

        repository.startOrResumeQuizAttempt("quiz-1").refusal().assertBoundElsewhere()
    }

    @Test
    fun `the same refusal reads the same on a start, an opened attempt, a save and a submit`() = runTest {
        givenQuiz(singleDevice = true)
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns boundElsewhere()
        coEvery { api.getQuizAttempt("attempt-1", PHONE) } returns boundElsewhere()
        coEvery { api.saveQuizAnswers("attempt-1", any(), PHONE) } returns boundElsewhere()
        coEvery { api.submitQuizAttempt("attempt-1", PHONE) } returns boundElsewhere()

        repository.startOrResumeQuizAttempt("quiz-1").refusal().assertBoundElsewhere()
        repository.getQuizAttempt("attempt-1").refusal().assertBoundElsewhere()
        (save(singleDevice = true) as Resource.Error).assertBoundElsewhere()
        repository.submitQuizAttempt("attempt-1", singleDevice = true).refusal().assertBoundElsewhere()
    }

    /** The setting went on after the quiz was read. Core's own sentence would send the student to the browser. */
    @Test
    fun `a refusal for a missing id asks for a retry, not for the browser`() = runTest {
        givenQuiz(singleDevice = false)
        coEvery { api.startQuizAttempt("quiz-1", any()) } returns errorResponse(
            400,
            errorEnvelope(code = "E-370038", message = "Kuis ini belum bisa dikerjakan di aplikasi. Buka lewat browser"),
        )

        val refusal = repository.startOrResumeQuizAttempt("quiz-1").refusal()

        assertEquals("${LmsErrors.QUIZ_DEVICE_ID_REQUIRED} (E-370038)", refusal.message)
        assertTrue(LmsErrors.isDeviceRefusal(refusal.code))
    }

    @Test
    fun `any other refusal keeps the server's sentence and is not a device refusal`() = runTest {
        coEvery { api.saveQuizAnswers("attempt-1", any(), PHONE) } returns
            errorResponse(400, errorEnvelope(code = "E-370012", message = "Pengerjaan sudah dikumpulkan"))

        val refusal = save(singleDevice = true) as Resource.Error

        assertEquals("Pengerjaan sudah dikumpulkan (quiz/autosave E-370012 400)", refusal.message)
        assertEquals(false, LmsErrors.isDeviceRefusal(refusal.code))
    }

    // ---- while answering ----

    /** Even with the setting off when the quiz was read: a teacher may turn it on while it is being answered. */
    @Test
    fun `a save, a submit and a leave report always name the phone`() = runTest {
        coEvery { api.saveQuizAnswers("attempt-1", any(), any()) } returns Response.success(LmsObjectResponse())
        coEvery { api.submitQuizAttempt("attempt-1", any()) } returns attempt()
        coEvery { api.reportQuizAppSwitch("attempt-1", any(), any()) } returns leaveCounted()

        for (singleDevice in listOf(true, false)) {
            save(singleDevice)
            repository.submitQuizAttempt("attempt-1", singleDevice).last()
        }
        repository.reportQuizAppSwitch("attempt-1", "report-1")

        coVerify(exactly = 2) { api.saveQuizAnswers("attempt-1", any(), PHONE) }
        coVerify(exactly = 2) { api.submitQuizAttempt("attempt-1", PHONE) }
        coVerify(exactly = 1) { api.reportQuizAppSwitch("attempt-1", any(), PHONE) }
    }

    @Test
    fun `a phone that cannot keep an id still answers a quiz with the setting off`() = runTest {
        phoneId = null
        coEvery { api.saveQuizAnswers("attempt-1", any(), null) } returns Response.success(LmsObjectResponse())
        coEvery { api.submitQuizAttempt("attempt-1", null) } returns attempt()

        assertTrue(save(singleDevice = false) is Resource.Success)
        assertTrue(repository.submitQuizAttempt("attempt-1", singleDevice = false).last() is Resource.Success)
    }

    /** The answers stay queued on the screen; the leave still goes, or backing out would never end. */
    @Test
    fun `a phone that lost its id holds back the save and the submit but not the leave report`() = runTest {
        phoneId = null
        coEvery { api.reportQuizAppSwitch("attempt-1", any(), null) } returns leaveCounted()

        assertEquals(LmsErrors.DEVICE_ID_UNAVAILABLE, (save(singleDevice = true) as Resource.Error).message)
        assertEquals(
            LmsErrors.DEVICE_ID_UNAVAILABLE,
            repository.submitQuizAttempt("attempt-1", singleDevice = true).refusal().message,
        )
        assertTrue(repository.reportQuizAppSwitch("attempt-1", "report-1") is Resource.Success)

        coVerify(exactly = 0) { api.saveQuizAnswers(any(), any(), any()) }
        coVerify(exactly = 0) { api.submitQuizAttempt(any(), any()) }
    }

    /** A locked attempt the teacher just reopened is opened by its id, before the quiz's switch is known. */
    @Test
    fun `an attempt opened by its own id always names the phone`() = runTest {
        coEvery { api.getQuizAttempt("attempt-1", PHONE) } returns attempt()

        assertTrue(repository.getQuizAttempt("attempt-1").last() is Resource.Success)
    }

    /** Lanjutkan opens by id (SG-769), and Core can only answer that some other device holds the attempt. */
    @Test
    fun `an attempt opened by its own id on a phone that cannot keep an id says what is wrong with the phone`() = runTest {
        phoneId = null
        coEvery { api.getQuizAttempt("attempt-1", null) } returns boundElsewhere()

        assertEquals(LmsErrors.DEVICE_ID_UNAVAILABLE, repository.getQuizAttempt("attempt-1").refusal().message)
    }

    // ---- harness ----

    private fun givenQuiz(
        singleDevice: Boolean,
        live: Boolean = false,
        lastStatus: String? = if (live) "IN_PROGRESS" else null,
    ) {
        coEvery { api.getQuizDetail("quiz-1") } returns Response.success(
            LmsObjectResponse(
                result = quizDto(
                    singleDevice = singleDevice,
                    myLastAttempt = lastStatus?.let { QuizLastAttemptDto(id = "attempt-9", status = it) },
                ),
            ),
        )
    }

    private suspend fun save(singleDevice: Boolean) = repository.saveQuizAnswers(
        "attempt-1",
        mapOf("question-1" to AnswerResponse.Essay("x")),
        flagged = emptySet(),
        singleDevice = singleDevice,
    )

    private fun attempt() = Response.success(LmsObjectResponse(result = quizAttemptDetailDto()))

    private fun leaveCounted() = Response.success(
        LmsObjectResponse(result = AppSwitchResultDto(appSwitchCount = 1, remainingWarnings = 2, locked = false)),
    )

    private fun <T> boundElsewhere(): Response<T> = errorResponse(
        409,
        errorEnvelope(code = "E-370037", message = "Kuis ini sedang dikerjakan di perangkat lain"),
    )

    private fun Resource.Error<*>.assertBoundElsewhere() {
        assertEquals("${LmsErrors.QUIZ_DEVICE_BOUND} (E-370037)", message)
        assertTrue(LmsErrors.isDeviceRefusal(code))
    }

    private suspend fun <T> Flow<Resource<T>>.refusal() = last() as Resource.Error<T>

    private companion object {
        const val PHONE = "phone-a"
    }
}
