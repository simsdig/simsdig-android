package com.android.feature.cbt.data.repository

import com.android.core.assessment.data.dto.AppSwitchReportBody
import com.android.core.common.Resource
import com.android.core.question.data.dto.AttemptAutosaveResultDto
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.BARE_404_BODY
import com.android.feature.cbt.EMPTY_ERRORS_404_BODY
import com.android.feature.cbt.UNPARSEABLE_404_BODY
import com.android.feature.cbt.appSwitchResultDto
import com.android.feature.cbt.data.remote.CbtApiService
import com.android.feature.cbt.data.remote.dto.CbtListResponse
import com.android.feature.cbt.data.remote.dto.CbtObjectResponse
import com.android.feature.cbt.data.remote.dto.ExamAppSwitchResultDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptAutosaveRequestDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptDetailDto
import com.android.feature.cbt.data.remote.dto.ExamAttemptStartRequestDto
import com.android.feature.cbt.data.remote.dto.ExamDetailDto
import com.android.feature.cbt.data.remote.dto.ExamIntegrityViolationRequestDto
import com.android.feature.cbt.data.remote.dto.ExamMeItemDto
import com.android.feature.cbt.domain.repository.CbtRepository
import com.android.feature.cbt.errorBody
import com.android.feature.cbt.examAttemptDetailDto
import com.android.feature.cbt.examAttemptDto
import com.android.feature.cbt.examDetailDto
import com.android.feature.cbt.examMeItemDto
import com.android.feature.cbt.integrityViolationResultDto
import com.android.feature.cbt.pinSchoolTimeZone
import com.android.feature.cbt.questionDto
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.io.StringWriter
import java.util.TimeZone

/**
 * The layer AND-133 actually broke, and the one nothing pinned.
 *
 * `CbtErrors.attemptTerminalMessage(code, errorBody, trustBare404)` is the whole fix, and
 * `CbtAttemptGoneErrorsTest` already pins that table exhaustively. What it cannot see is which
 * mapper `CbtRepositoryImpl` hands each endpoint — that pairing is six hand-written references,
 * and one copy-pasted `examAttemptErrorMessage` in the 5-minute location report restores the
 * regression with every existing test still green. So every assertion below goes through the repository and
 * reads the message a real `Response.error(...)` produces.
 *
 * The other half is the retry policy. `retryWithBackoff` catches `IOException` and nothing else, so
 * an unsuccessful `Response` is one call and not three; and five of the nine endpoints must not
 * be wrapped in it at all, because each one either mutates state, appends a row, or is superseded
 * by its own next tick.
 */
@OptIn(ExperimentalCoroutinesApi::class) // testScheduler.currentTime, for the backoff assertion
class CbtRepositoryImplTest {

    private val api = mockk<CbtApiService>()

    /** Typed as the interface so every call below reads the way a use case would make it. */
    private val repository: CbtRepository = CbtRepositoryImpl(api)

    private lateinit var previousZone: TimeZone

    @Before
    fun pinZone() {
        previousZone = pinSchoolTimeZone()
    }

    @After
    fun restoreZone() {
        TimeZone.setDefault(previousZone)
    }

    private fun <T> httpError(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    private fun stamped(message: String, code: String) = "$message ($code)"

    private fun Resource<*>.errorMessage(): String {
        assertTrue("expected an error, got $this", this is Resource.Error)
        return message!!
    }

    // ---- which mapper each attempt endpoint uses (AND-133) ------------------------------------

    /**
     * The four calls that carry the student's work. A 404 with nothing readable in it still ends
     * the attempt: if the GET, the autosave, the submit or the app-switch route answers with
     * nothing to read, there is nowhere left to save the answers either way.
     */
    @Test
    fun `a bare 404 ends the attempt on every call that carries the student's work`() = runTest {
        listOf(BARE_404_BODY, UNPARSEABLE_404_BODY, EMPTY_ERRORS_404_BODY).forEach { body ->
            coEvery { api.getExamAttempt(any()) } returns httpError(404, body)
            coEvery { api.saveExamAnswers(any(), any()) } returns httpError(404, body)
            coEvery { api.submitExamAttempt(any()) } returns httpError(404, body)
            coEvery { api.reportAppSwitch(any(), any()) } returns httpError(404, body)

            assertEquals(CbtErrors.ATTEMPT_GONE, repository.getExamAttempt("attempt-1").errorMessage())
            assertEquals(CbtErrors.ATTEMPT_GONE, repository.saveExamAnswers("attempt-1", oneAnswer()).errorMessage())
            assertEquals(CbtErrors.ATTEMPT_GONE, repository.submitExamAttempt("attempt-1").errorMessage())
            assertEquals(CbtErrors.ATTEMPT_GONE, repository.reportAppSwitch("attempt-1", "report-1").errorMessage())
        }
    }

    /**
     * The two the runner fires and forgets. This is the regression itself: before AND-133 a stray
     * 404 from a proctoring call ended a live exam a second after the questions rendered.
     */
    @Test
    fun `a bare 404 never ends the attempt on a fire-and-forget proctoring call`() = runTest {
        listOf(BARE_404_BODY, UNPARSEABLE_404_BODY, EMPTY_ERRORS_404_BODY).forEach { body ->
            coEvery { api.reportExamLocation(any(), any()) } returns httpError(404, body)
            coEvery { api.reportIntegrityViolation(any(), any()) } returns httpError(404, body)

            val messages = listOf(
                repository.reportExamLocation("attempt-1", -0.5, 117.1).errorMessage(),
                repository.reportIntegrityViolation("attempt-1", "SCREEN_RECORDING").errorMessage(),
            )

            messages.forEach { message ->
                assertEquals(CbtErrors.EXAM_ATTEMPT_NOT_FOUND, message)
                assertFalse("a bare 404 must not read as unreachable", CbtErrors.isAttemptUnreachable(message))
            }
        }
    }

    /** The same calls, with the registry code that *is* authoritative — the attempt really is gone. */
    @Test
    fun `an explicit E-310002 ends the attempt on every one of the six attempt endpoints`() = runTest {
        val body = errorBody(CbtErrors.ATTEMPT_GONE_CODE)
        val gone = stamped(CbtErrors.ATTEMPT_GONE, CbtErrors.ATTEMPT_GONE_CODE)

        coEvery { api.getExamAttempt(any()) } returns httpError(404, body)
        coEvery { api.saveExamAnswers(any(), any()) } returns httpError(404, body)
        coEvery { api.submitExamAttempt(any()) } returns httpError(404, body)
        coEvery { api.reportAppSwitch(any(), any()) } returns httpError(404, body)
        coEvery { api.reportExamLocation(any(), any()) } returns httpError(404, body)
        coEvery { api.reportIntegrityViolation(any(), any()) } returns httpError(404, body)

        val messages = mapOf(
            "get" to repository.getExamAttempt("attempt-1").errorMessage(),
            "autosave" to repository.saveExamAnswers("attempt-1", oneAnswer()).errorMessage(),
            "submit" to repository.submitExamAttempt("attempt-1").errorMessage(),
            "app-switch" to repository.reportAppSwitch("attempt-1", "report-1").errorMessage(),
            "location" to repository.reportExamLocation("attempt-1", -0.5, 117.1).errorMessage(),
            "integrity" to repository.reportIntegrityViolation("attempt-1", "ROOT").errorMessage(),
        )

        messages.forEach { (name, message) ->
            assertEquals(name, gone, message)
            assertTrue(name, CbtErrors.isAttemptUnreachable(message))
        }
    }

    @Test
    fun `a closed attempt is what the autosave and the submit report on a 400`() = runTest {
        coEvery { api.saveExamAnswers(any(), any()) } returns httpError(400, BARE_404_BODY)
        coEvery { api.submitExamAttempt(any()) } returns httpError(400, BARE_404_BODY)

        val save = repository.saveExamAnswers("attempt-1", oneAnswer()).errorMessage()
        val submit = repository.submitExamAttempt("attempt-1").errorMessage()

        assertEquals(CbtErrors.ATTEMPT_CLOSED, save)
        assertEquals(CbtErrors.ATTEMPT_CLOSED, submit)
        assertTrue(CbtErrors.isAttemptClosed(save))
        assertTrue(CbtErrors.isAttemptClosed(submit))
    }

    @Test
    fun `the exam detail endpoint speaks the roster refusal, not the attempt one`() = runTest {
        coEvery { api.getExamDetail(any()) } returns httpError(403, BARE_404_BODY)
        assertEquals(CbtErrors.EXAM_NOT_ROSTERED_DETAIL, repository.getExamDetail("exam-1").errorMessage())

        coEvery { api.getExamDetail(any()) } returns httpError(404, BARE_404_BODY)
        assertEquals(CbtErrors.EXAM_NOT_FOUND, repository.getExamDetail("exam-1").errorMessage())
    }

    @Test
    fun `attempt start speaks its own guard vocabulary`() = runTest {
        coEvery { api.startExamAttempt(any(), any()) } returns httpError(404, BARE_404_BODY)
        assertEquals(CbtErrors.NOT_ROSTERED, startAttempt().errorMessage())

        coEvery { api.startExamAttempt(any(), any()) } returns httpError(409, BARE_404_BODY)
        assertEquals(CbtErrors.DEVICE_CONFLICT, startAttempt().errorMessage())

        coEvery { api.startExamAttempt(any(), any()) } returns
            httpError(400, errorBody("E-310020", field = "passcode"))
        assertEquals(stamped(CbtErrors.WRONG_PASSCODE, "E-310020"), startAttempt().errorMessage())

        coEvery { api.startExamAttempt(any(), any()) } returns httpError(400, BARE_404_BODY)
        assertEquals(CbtErrors.EXAM_NOT_AVAILABLE, startAttempt().errorMessage())
    }

    @Test
    fun `a stale integrity token refusal carries its code beside the stamped message`() = runTest {
        coEvery { api.startExamAttempt(any(), any()) } returns
            httpError(400, errorBody(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE))

        val result = startAttempt() as Resource.Error

        assertEquals(
            stamped(CbtErrors.INTEGRITY_TOKEN_INVALID, CbtErrors.INTEGRITY_TOKEN_INVALID_CODE),
            result.message,
        )
        assertEquals(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE, result.code)
        assertTrue(CbtErrors.isIntegrityTokenInvalid(result.code))
    }

    @Test
    fun `a start refusal without an envelope carries no code`() = runTest {
        coEvery { api.startExamAttempt(any(), any()) } returns httpError(409, BARE_404_BODY)

        val result = startAttempt() as Resource.Error

        assertEquals(null, result.code)
        assertFalse(CbtErrors.isIntegrityTokenInvalid(result.code))
    }

    @Test
    fun `a 401 on an attempt call is flagged unauthorized as well as worded as an expired session`() =
        runTest {
            coEvery { api.getExamAttempt(any()) } returns httpError(401, BARE_404_BODY)

            val result = repository.getExamAttempt("attempt-1") as Resource.Error
            assertEquals(CbtErrors.SESSION_EXPIRED, result.message)
            assertTrue(result.isUnauthorized)
        }

    @Test
    fun `the roster list has no fixed wording and falls back to the envelope`() = runTest {
        coEvery { api.getMyExams(any(), any()) } returns httpError(500, errorBody("E-100001", message = "Boom"))

        assertEquals(stamped("Boom", "E-100001"), repository.getMyExams().errorMessage())
    }

    // ---- retry policy --------------------------------------------------------------------------

    @Test
    fun `the four safe reads retry an IOException three times`() = runTest {
        coEvery { api.getMyExams(any(), any()) } throws IOException("offline")
        coEvery { api.getExamAttempt(any()) } throws IOException("offline")
        coEvery { api.getExamDetail(any()) } throws IOException("offline")
        coEvery { api.saveExamAnswers(any(), any()) } throws IOException("offline")

        assertEquals(CbtErrors.CONNECTION_ERROR, repository.getMyExams().errorMessage())
        assertEquals(CbtErrors.CONNECTION_ERROR, repository.getExamAttempt("attempt-1").errorMessage())
        assertEquals(CbtErrors.CONNECTION_ERROR, repository.getExamDetail("exam-1").errorMessage())
        assertEquals(CbtErrors.CONNECTION_ERROR, repository.saveExamAnswers("attempt-1", oneAnswer()).errorMessage())

        coVerify(exactly = 3) { api.getMyExams(any(), any()) }
        coVerify(exactly = 3) { api.getExamAttempt(any()) }
        coVerify(exactly = 3) { api.getExamDetail(any()) }
        coVerify(exactly = 3) { api.saveExamAnswers(any(), any()) }
    }

    @Test
    fun `the backoff between those three attempts is one second then two`() = runTest {
        coEvery { api.getExamAttempt(any()) } throws IOException("offline")
        val startedAt = testScheduler.currentTime

        repository.getExamAttempt("attempt-1")

        assertEquals(3_000L, testScheduler.currentTime - startedAt)
    }

    /** A back-out leaves unreported only on Core's own refusal (SG-273); a proxy's page or a 5xx is not one. */
    @Test
    fun `an app-switch report tells Core's refusal from a failure to answer`() = runTest {
        coEvery { api.reportAppSwitch(any(), any()) } throws IOException("offline")
        val offline = repository.reportAppSwitch("attempt-1", "report-1") as Resource.Error
        assertEquals(CbtErrors.CONNECTION_ERROR, offline.message)
        assertTrue(offline.isOffline)
        assertFalse(offline.isRefused)

        coEvery { api.reportAppSwitch(any(), any()) } returns httpError(400, errorBody("E-310021", message = "Ditutup"))
        val refused = repository.reportAppSwitch("attempt-1", "report-1") as Resource.Error
        assertTrue(refused.isRefused)
        assertFalse(refused.isOffline)

        coEvery { api.reportAppSwitch(any(), any()) } returns httpError(400, BARE_404_BODY)
        assertTrue(
            "a closed attempt is final, as a submit reads it",
            (repository.reportAppSwitch("attempt-1", "report-1") as Resource.Error).isRefused,
        )

        coEvery { api.reportAppSwitch(any(), any()) } returns httpError(403, UNPARSEABLE_404_BODY)
        assertFalse((repository.reportAppSwitch("attempt-1", "report-1") as Resource.Error).isRefused)

        coEvery { api.reportAppSwitch(any(), any()) } returns httpError(503, errorBody("E-000001"))
        assertFalse((repository.reportAppSwitch("attempt-1", "report-1") as Resource.Error).isRefused)
    }

    /** The id goes out unchanged, so Core counts a resent back-out once (SG-307). */
    @Test
    fun `an app-switch report carries its reportId`() = runTest {
        val body = slot<AppSwitchReportBody>()
        coEvery { api.reportAppSwitch("attempt-1", capture(body)) } returns Response.success(
            CbtObjectResponse(success = true, result = appSwitchResultDto()),
        )

        repository.reportAppSwitch("attempt-1", "report-1")

        assertEquals(AppSwitchReportBody("report-1"), body.captured)
    }

    /**
     * The five that must reach the API exactly once. Each has its own reason — a mutating POST
     * must not be blindly re-sent, a counter or an evidence row must not be double-written, and a
     * stale position resent late is worse than the next tick's fresh one — but the assertion is
     * the same for all of them, so they are pinned as one table.
     */
    @Test
    fun `the five non-retrying calls reach the API exactly once, even on an IOException`() = runTest {
        coEvery { api.startExamAttempt(any(), any()) } throws IOException("offline")
        coEvery { api.submitExamAttempt(any()) } throws IOException("offline")
        coEvery { api.reportAppSwitch(any(), any()) } throws IOException("offline")
        coEvery { api.reportExamLocation(any(), any()) } throws IOException("offline")
        coEvery { api.reportIntegrityViolation(any(), any()) } throws IOException("offline")

        startAttempt()
        repository.submitExamAttempt("attempt-1")
        repository.reportAppSwitch("attempt-1", "report-1")
        repository.reportExamLocation("attempt-1", -0.5, 117.1)
        repository.reportIntegrityViolation("attempt-1", "ROOT")

        coVerify(exactly = 1) { api.startExamAttempt(any(), any()) }
        coVerify(exactly = 1) { api.submitExamAttempt(any()) }
        coVerify(exactly = 1) { api.reportAppSwitch(any(), any()) }
        coVerify(exactly = 1) { api.reportExamLocation(any(), any()) }
        coVerify(exactly = 1) { api.reportIntegrityViolation(any(), any()) }
    }

    @Test
    fun `a 500 is asked once even on a retrying call — the backoff catches IOException alone`() =
        runTest {
            coEvery { api.getMyExams(any(), any()) } returns httpError(500, BARE_404_BODY)

            repository.getMyExams()

            coVerify(exactly = 1) { api.getMyExams(any(), any()) }
        }

    // ---- failures that are not the reader's internet ---------------------------------------------

    /**
     * Every endpoint has the same three-catch tail, and the order is what matters: an `IOException`
     * is the reader's connection, an `HttpException` is the server, and anything else is a bug worth
     * quoting verbatim. Telling a student their internet is broken when it is the exam server that
     * answered sends them to re-check the one thing that was already fine.
     */
    @Test
    fun `a server-side exception is reported as a server error on every endpoint`() = runTest {
        stubEverythingThrowing(HttpException(httpError<Any>(500, BARE_404_BODY)))

        everyCall().forEach { (name, result) -> assertEquals(name, CbtErrors.SERVER_ERROR, result.message) }
    }

    @Test
    fun `an unexpected exception is quoted rather than reshaped into a connection problem`() =
        runTest {
            stubEverythingThrowing(IllegalStateException("Expected BEGIN_OBJECT but was STRING"))

            everyCall().forEach { (name, result) ->
                assertEquals(name, "Expected BEGIN_OBJECT but was STRING", result.message)
            }
        }

    @Test
    fun `an unexpected exception with nothing to say falls back to the generic error`() = runTest {
        stubEverythingThrowing(IllegalStateException())

        everyCall().forEach { (name, result) -> assertEquals(name, CbtErrors.UNEXPECTED_ERROR, result.message) }
    }

    @Test
    fun `a dropped connection is reported as one on every endpoint`() = runTest {
        stubEverythingThrowing(IOException("offline"))

        everyCall().forEach { (name, result) -> assertEquals(name, CbtErrors.CONNECTION_ERROR, result.message) }
    }

    @Test
    fun `an autosave with nothing to save never reaches the API at all`() = runTest {
        val result = repository.saveExamAnswers("attempt-1", emptyMap())

        assertTrue(result is Resource.Success)
        coVerify(exactly = 0) { api.saveExamAnswers(any(), any()) }
    }

    // ---- the list cache ------------------------------------------------------------------------

    @Test
    fun `a cache-first read is served without touching the API a second time`() = runTest {
        coEvery { api.getMyExams(any(), any()) } returns
            Response.success(CbtListResponse(success = true, result = listOf(examMeItemDto())))

        repository.getMyExams()
        val cached = repository.getMyExams()

        assertEquals(listOf("exam-1"), (cached as Resource.Success).data!!.map { it.id })
        coVerify(exactly = 1) { api.getMyExams(any(), any()) }
    }

    @Test
    fun `a forced refresh goes past the cache`() = runTest {
        coEvery { api.getMyExams(any(), any()) } returns
            Response.success(CbtListResponse(success = true, result = listOf(examMeItemDto())))

        repository.getMyExams()
        repository.getMyExams(forceRefresh = true)

        coVerify(exactly = 2) { api.getMyExams(any(), any()) }
    }

    /**
     * The cached roster is the one place the app keeps an attempt id across screens, so a terminal
     * refusal from any attempt-scoped call has to drop it — the id can only lead back into the same
     * refusal. Keyed on the *mapped message*, not the status: a report answered with a 403 or a bare
     * 404 has not ended the attempt, and throwing the cache away on every such tick would leave it
     * doing nothing at all.
     */
    @Test
    fun `an E-310002 from an attempt call throws the roster cache away`() = runTest {
        coEvery { api.getMyExams(any(), any()) } returns
            Response.success(CbtListResponse(success = true, result = listOf(examMeItemDto())))
        coEvery { api.reportExamLocation(any(), any()) } returns
            httpError(404, errorBody(CbtErrors.ATTEMPT_GONE_CODE))

        repository.getMyExams()
        repository.reportExamLocation("attempt-1", -0.5, 117.1)
        repository.getMyExams()

        coVerify(exactly = 2) { api.getMyExams(any(), any()) }
    }

    @Test
    fun `a 403 with no terminal code from a report leaves the roster cache alone`() = runTest {
        coEvery { api.getMyExams(any(), any()) } returns
            Response.success(CbtListResponse(success = true, result = listOf(examMeItemDto())))
        coEvery { api.reportIntegrityViolation(any(), any()) } returns httpError(403, BARE_404_BODY)

        repository.getMyExams()
        repository.reportIntegrityViolation("attempt-1", "ROOT")
        repository.getMyExams()

        coVerify(exactly = 1) { api.getMyExams(any(), any()) }
    }

    @Test
    fun `a bare 404 from the location report leaves the roster cache alone too`() = runTest {
        // The other half of AND-133: not only must the runner survive it, the cached attempt id it
        // is still holding must survive it as well.
        coEvery { api.getMyExams(any(), any()) } returns
            Response.success(CbtListResponse(success = true, result = listOf(examMeItemDto())))
        coEvery { api.reportExamLocation(any(), any()) } returns httpError(404, BARE_404_BODY)

        repository.getMyExams()
        repository.reportExamLocation("attempt-1", -0.5, 117.1)
        repository.getMyExams()

        coVerify(exactly = 1) { api.getMyExams(any(), any()) }
    }

    @Test
    fun `a started attempt invalidates the roster cache, whose attempt summary is now stale`() =
        runTest {
            coEvery { api.getMyExams(any(), any()) } returns
                Response.success(CbtListResponse(success = true, result = listOf(examMeItemDto())))
            coEvery { api.startExamAttempt(any(), any()) } returns
                Response.success(CbtObjectResponse(success = true, result = examAttemptDto()))

            repository.getMyExams()
            startAttempt()
            repository.getMyExams()

            coVerify(exactly = 2) { api.getMyExams(any(), any()) }
        }

    @Test
    fun `a submitted attempt invalidates the roster cache as well`() = runTest {
        coEvery { api.getMyExams(any(), any()) } returns
            Response.success(CbtListResponse(success = true, result = listOf(examMeItemDto())))
        coEvery { api.submitExamAttempt(any()) } returns Response.success(
            CbtObjectResponse(success = true, result = examAttemptDetailDto(status = "SUBMITTED")),
        )

        repository.getMyExams()
        repository.submitExamAttempt("attempt-1")
        repository.getMyExams()

        coVerify(exactly = 2) { api.getMyExams(any(), any()) }
    }

    // ---- successful bodies that still are not results ------------------------------------------

    @Test
    fun `a 2xx with no body at all is reported as empty rather than as success`() = runTest {
        coEvery { api.getMyExams(any(), any()) } returns
            Response.success<CbtListResponse<ExamMeItemDto>>(null)
        coEvery { api.getExamAttempt(any()) } returns
            Response.success<CbtObjectResponse<ExamAttemptDetailDto>>(null)

        assertEquals(CbtErrors.EMPTY_RESPONSE, repository.getMyExams().errorMessage())
        assertEquals(CbtErrors.EMPTY_RESPONSE, repository.getExamAttempt("attempt-1").errorMessage())
    }

    @Test
    fun `a 2xx whose envelope says success false carries the envelope's own message`() = runTest {
        coEvery { api.getExamDetail(any()) } returns
            Response.success(CbtObjectResponse(success = false, message = "Ujian sedang dikunci"))

        assertEquals("Ujian sedang dikunci", repository.getExamDetail("exam-1").errorMessage())
    }

    @Test
    fun `a 2xx whose envelope says success false and says nothing falls back to the generic error`() =
        runTest {
            coEvery { api.getExamDetail(any()) } returns
                Response.success(CbtObjectResponse<ExamDetailDto>(success = false, message = null))

            assertEquals(CbtErrors.UNEXPECTED_ERROR, repository.getExamDetail("exam-1").errorMessage())
        }

    @Test
    fun `a 2xx whose result the mapper refuses reads as an unexpected error, not a degraded load`() =
        runTest {
            // The unrecognised attempt status from ExamMappersTest, seen from one layer up: a null
            // out of the mapper is a failed load, so the runner never renders a half-known attempt.
            coEvery { api.getExamAttempt(any()) } returns Response.success(
                CbtObjectResponse(success = true, result = examAttemptDetailDto(status = "ABANDONED")),
            )
            coEvery { api.startExamAttempt(any(), any()) } returns Response.success(
                CbtObjectResponse(success = true, result = examAttemptDto(status = "ABANDONED")),
            )
            coEvery { api.reportAppSwitch(any(), any()) } returns Response.success(
                CbtObjectResponse(success = true, result = ExamAppSwitchResultDto(appSwitchCount = null)),
            )

            assertEquals(CbtErrors.UNEXPECTED_ERROR, repository.getExamAttempt("attempt-1").errorMessage())
            assertEquals(CbtErrors.UNEXPECTED_ERROR, startAttempt().errorMessage())
            assertEquals(CbtErrors.UNEXPECTED_ERROR, repository.reportAppSwitch("attempt-1", "report-1").errorMessage())
        }

    // ---- what actually goes out on the wire ----------------------------------------------------

    @Test
    fun `a blank passcode is dropped from the start payload rather than sent as an empty string`() =
        runTest {
            val body = slot<ExamAttemptStartRequestDto>()
            coEvery { api.startExamAttempt(any(), capture(body)) } returns
                Response.success(CbtObjectResponse(success = true, result = examAttemptDto()))

            repository.startExamAttempt(
                examId = "exam-1",
                passcode = "   ",
                deviceId = "device-1",
                integrityToken = "token-1",
                integritySignals = emptyList(),
            )

            assertEquals(null, body.captured.passcode)
            assertEquals("MOBILE", body.captured.surface)
            assertEquals("token-1", body.captured.integrityToken)
            // An empty array is a positive "client says clean" claim and must survive as one —
            // omitting the field instead records "did not check" (CR-539).
            assertEquals(emptyList<String>(), body.captured.integritySignals)
        }

    @Test
    fun `a passcode with stray spaces is trimmed before it is checked`() = runTest {
        val body = slot<ExamAttemptStartRequestDto>()
        coEvery { api.startExamAttempt(any(), capture(body)) } returns
            Response.success(CbtObjectResponse(success = true, result = examAttemptDto()))

        repository.startExamAttempt(examId = "exam-1", passcode = "  ABC123 ", deviceId = "device-1")

        assertEquals("ABC123", body.captured.passcode)
    }

    @Test
    fun `a violation detail longer than 200 characters is truncated rather than refused`() = runTest {
        val body = slot<ExamIntegrityViolationRequestDto>()
        coEvery { api.reportIntegrityViolation(any(), capture(body)) } returns Response.success(
            CbtObjectResponse(success = true, result = integrityViolationResultDto()),
        )

        repository.reportIntegrityViolation("attempt-1", "DEBUGGING", detail = "x".repeat(500))

        assertEquals(200, body.captured.detail!!.length)
        assertEquals("DEBUGGING", body.captured.reason)
    }

    @Test
    fun `a violation with no detail sends none`() = runTest {
        val body = slot<ExamIntegrityViolationRequestDto>()
        coEvery { api.reportIntegrityViolation(any(), capture(body)) } returns Response.success(
            CbtObjectResponse(success = true, result = integrityViolationResultDto()),
        )

        repository.reportIntegrityViolation("attempt-1", "ROOT", detail = null)

        assertEquals(null, body.captured.detail)
    }

    @Test
    fun `an autosave that stored only part of the batch names the refused question ids`() = runTest {
        coEvery { api.saveExamAnswers(any(), any()) } returns
            Response.success(CbtObjectResponse(result = AttemptAutosaveResultDto(refusedQuestionIds = listOf("q-2"))))

        val result = repository.saveExamAnswers("attempt-1", oneAnswer())

        assertEquals(setOf("q-2"), (result as Resource.Success).data)
    }

    /** A 204 has no body and refused nothing. */
    @Test
    fun `an autosave answered with no body refused nothing`() = runTest {
        coEvery { api.saveExamAnswers(any(), any()) } returns Response.success<CbtObjectResponse<AttemptAutosaveResultDto>>(204, null)

        val result = repository.saveExamAnswers("attempt-1", oneAnswer())

        assertEquals(emptySet<String>(), (result as Resource.Success).data)
    }

    @Test
    fun `the autosave sends one entry per answer, keyed by exam question id`() = runTest {
        val body = slot<ExamAttemptAutosaveRequestDto>()
        coEvery { api.saveExamAnswers(any(), capture(body)) } returns Response.success(CbtObjectResponse())

        repository.saveExamAnswers(
            attemptId = "attempt-1",
            answers = mapOf(
                "q-1" to AnswerResponse.SingleChoice("opt-b"),
                "q-2" to AnswerResponse.Essay("jawaban panjang"),
            ),
        )

        assertEquals(setOf("q-1", "q-2"), body.captured.answers.map { it.examQuestionId }.toSet())
        assertEquals(
            "<p>jawaban panjang</p>",
            body.captured.answers.single { it.examQuestionId == "q-2" }.response!!.text,
        )
    }

    @Test
    fun `an essay with a less-than sign is stored whole and reopens as typed`() = runTest {
        val typed = "Jika a<b maka hasilnya positif\nJadi b>a & c"
        val body = slot<ExamAttemptAutosaveRequestDto>()
        coEvery { api.saveExamAnswers(any(), capture(body)) } returns Response.success(CbtObjectResponse())

        repository.saveExamAnswers("attempt-1", mapOf("q-1" to AnswerResponse.Essay(typed)))

        val stored = body.captured.answers.single()
        assertEquals("<p>Jika a&lt;b maka hasilnya positif</p><p>Jadi b&gt;a &amp; c</p>", stored.response!!.text)

        val attempt = examAttemptDetailDto(questions = listOf(questionDto(type = "ESSAY")), answers = listOf(stored))
        coEvery { api.getExamAttempt("attempt-1") } returns
            Response.success(CbtObjectResponse(success = true, result = attempt))

        val reopened = (repository.getExamAttempt("attempt-1") as Resource.Success).data!!.answers.getValue("q-1")
        assertEquals(typed, (reopened as AnswerResponse.Essay).text)
    }

    /** An infinite number cannot be written as JSON, so one would keep every answer of the batch from being saved. */
    @Test
    fun `a number too large to send does not hold back the other answers`() = runTest {
        val body = slot<ExamAttemptAutosaveRequestDto>()
        coEvery { api.saveExamAnswers(any(), capture(body)) } returns Response.success(CbtObjectResponse())

        repository.saveExamAnswers(
            attemptId = "attempt-1",
            answers = mapOf(
                "q-1" to AnswerResponse.Numeric("1e400"),
                "q-2" to AnswerResponse.Numeric("NaN"),
                "q-3" to AnswerResponse.Numeric("1.250.000"),
            ),
        )

        // Written as Retrofit's converter does. Gson.toJson would let an infinite number through.
        val json = StringWriter()
        Gson().getAdapter(ExamAttemptAutosaveRequestDto::class.java).write(Gson().newJsonWriter(json), body.captured)
        val sent = JsonParser.parseString(json.toString()).asJsonObject.getAsJsonArray("answers")
            .associate { it.asJsonObject["examQuestionId"].asString to it.asJsonObject["response"].asJsonObject }
        assertEquals(JsonObject(), sent["q-1"])
        assertEquals(JsonObject(), sent["q-2"])
        assertEquals(1250000.0, sent.getValue("q-3")["value"].asDouble, 0.0)
    }

    // ---- the happy paths, so the mappers are actually exercised through the repository ---------

    @Test
    fun `a roster, an exam, an attempt and a violation all come back mapped`() = runTest {
        coEvery { api.getMyExams(any(), any()) } returns Response.success(
            CbtListResponse(success = true, result = listOf(examMeItemDto(id = "exam-9"))),
        )
        coEvery { api.getExamDetail(any()) } returns Response.success(
            CbtObjectResponse(success = true, result = examDetailDto(id = "exam-9", requiresPasscode = true)),
        )
        coEvery { api.getExamAttempt(any()) } returns Response.success(
            CbtObjectResponse(success = true, result = examAttemptDetailDto(appSwitchCount = 2)),
        )
        coEvery { api.reportIntegrityViolation(any(), any()) } returns Response.success(
            CbtObjectResponse(success = true, result = integrityViolationResultDto(violationCount = 4)),
        )
        coEvery { api.reportAppSwitch(any(), any()) } returns Response.success(
            CbtObjectResponse(success = true, result = appSwitchResultDto(appSwitchCount = 3, locked = true)),
        )
        coEvery { api.reportExamLocation(any(), any()) } returns Response.success(Unit)

        assertEquals(listOf("exam-9"), (repository.getMyExams().data)!!.map { it.id })
        val detail = repository.getExamDetail("exam-9").data!!
        assertEquals("exam-9", detail.id)
        assertTrue(detail.requiresPasscode)
        assertEquals(2, repository.getExamAttempt("attempt-1").data!!.appSwitchCount)
        assertEquals(4, repository.reportIntegrityViolation("attempt-1", "ROOT").data!!.violationCount)
        assertEquals(true, repository.reportAppSwitch("attempt-1", "report-1").data!!.locked)
        assertTrue(repository.reportExamLocation("attempt-1", -0.5, 117.1) is Resource.Success)
    }

    private suspend fun startAttempt() = repository.startExamAttempt(
        examId = "exam-1",
        passcode = null,
        deviceId = "device-1",
    )

    private fun oneAnswer(): Map<String, AnswerResponse> =
        mapOf("q-1" to AnswerResponse.SingleChoice("opt-b"))

    private fun stubEverythingThrowing(failure: Throwable) {
        coEvery { api.getMyExams(any(), any()) } throws failure
        coEvery { api.getExamDetail(any()) } throws failure
        coEvery { api.startExamAttempt(any(), any()) } throws failure
        coEvery { api.getExamAttempt(any()) } throws failure
        coEvery { api.saveExamAnswers(any(), any()) } throws failure
        coEvery { api.submitExamAttempt(any()) } throws failure
        coEvery { api.reportAppSwitch(any(), any()) } throws failure
        coEvery { api.reportExamLocation(any(), any()) } throws failure
        coEvery { api.reportIntegrityViolation(any(), any()) } throws failure
    }

    /** All nine endpoints, once each — the tail every one of them shares. */
    private suspend fun everyCall(): Map<String, Resource<*>> = mapOf(
        "getMyExams" to repository.getMyExams(),
        "getExamDetail" to repository.getExamDetail("exam-1"),
        "startExamAttempt" to startAttempt(),
        "getExamAttempt" to repository.getExamAttempt("attempt-1"),
        "saveExamAnswers" to repository.saveExamAnswers("attempt-1", oneAnswer()),
        "submitExamAttempt" to repository.submitExamAttempt("attempt-1"),
        "reportAppSwitch" to repository.reportAppSwitch("attempt-1", "report-1"),
        "reportExamLocation" to repository.reportExamLocation("attempt-1", -0.5, 117.1),
        "reportIntegrityViolation" to repository.reportIntegrityViolation("attempt-1", "ROOT"),
    )
}
