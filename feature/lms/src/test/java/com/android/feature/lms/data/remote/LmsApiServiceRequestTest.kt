package com.android.feature.lms.data.remote

import com.android.core.assessment.data.dto.AppSwitchReportBody
import com.android.core.question.data.QuestionMappers
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.data.remote.dto.AddAttachmentRequestDto
import com.android.feature.lms.data.remote.dto.CreateSubmissionRequestDto
import com.android.feature.lms.data.remote.dto.QuizAnswerSaveDto
import com.android.feature.lms.data.remote.dto.QuizAttemptLocationRequestDto
import com.android.feature.lms.data.remote.dto.QuizAutosaveRequestDto
import com.android.feature.lms.data.remote.dto.QuizStartRequestDto
import com.android.feature.lms.data.remote.dto.UpdateSubmissionRequestDto
import com.google.gson.JsonParser
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlinx.coroutines.test.runTest
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Guards the wire shape of the LMS requests against the OpenAPI contract.
 *
 * `POST /assignments/{id}/submissions` declares an `application/json` requestBody, so it MUST go out
 * with a JSON body and a `Content-Type` — a bodiless Retrofit `@POST` sends `Content-Length: 0` and
 * no content type, which the server's JSON validator answers with a 500 (AND-62). `POST
 * /assignment-submissions/{id}/submit` and `/unsubmit` declare no requestBody, so they must stay
 * bodiless. `GET /courses` is paginated and must pin its page size (AND-84).
 */
class LmsApiServiceRequestTest {

    /** Captures the outbound request and short-circuits with an empty envelope — no server needed. */
    private class CapturingInterceptor : Interceptor {
        var request: Request? = null

        override fun intercept(chain: Interceptor.Chain): Response {
            val captured = chain.request()
            request = captured
            return Response.Builder()
                .request(captured)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"success":true,"result":null}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun retrofitWith(capture: CapturingInterceptor): Retrofit =
        Retrofit.Builder()
            .baseUrl("https://example.test/")
            .client(OkHttpClient.Builder().addInterceptor(capture).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    private fun serviceWith(capture: CapturingInterceptor): LmsApiService =
        retrofitWith(capture).create(LmsApiService::class.java)

    private fun teacherServiceWith(capture: CapturingInterceptor): TeacherLmsApiService =
        retrofitWith(capture).create(TeacherLmsApiService::class.java)

    private fun Request.bodyAsString(): String =
        Buffer().also { body?.writeTo(it) }.readUtf8()

    /**
     * `GET /courses` spreads the backend's `PaginationQuerySchema`, whose `limit` defaults to `10`
     * (AND-84). A rombel carries 12–16 mapel, so an unparameterised call silently drops the tail;
     * the query must pin the max page size the server accepts. Both roles read the same route, so
     * both are asserted — and calling with no arguments is exactly how the repositories call it,
     * which is what proves the Kotlin defaults actually reach the wire.
     */
    @Test
    fun `getCourses pins page and limit so the list is never truncated at ten`() = runTest {
        val studentCapture = CapturingInterceptor()
        serviceWith(studentCapture).getCourses()
        assertEquals(
            "https://example.test/api/courses?page=1&limit=1000",
            requireNotNull(studentCapture.request).url.toString(),
        )

        val teacherCapture = CapturingInterceptor()
        teacherServiceWith(teacherCapture).getCourses()
        assertEquals(
            "https://example.test/api/courses?page=1&limit=1000",
            requireNotNull(teacherCapture.request).url.toString(),
        )
    }

    @Test
    fun `createSubmission sends a JSON body with an application json content type`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).createSubmission("assignment-1", CreateSubmissionRequestDto())

        val request = requireNotNull(capture.request)
        assertEquals("POST", request.method)
        assertEquals(
            "https://example.test/api/assignments/assignment-1/submissions",
            request.url.toString(),
        )
        assertNotNull("bodiless POST would send no Content-Type", request.body?.contentType())
        assertEquals("application", request.body?.contentType()?.type)
        assertEquals("json", request.body?.contentType()?.subtype)
        // textContent is null for a file-only turn-in and Gson omits nulls — `{}` is still a valid
        // JSON object, which is the whole point: the validator needs *something* to parse.
        assertEquals("{}", request.bodyAsString())
    }

    @Test
    fun `createSubmission carries textContent when one is supplied`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).createSubmission("assignment-1", CreateSubmissionRequestDto("halo"))

        assertEquals("""{"textContent":"halo"}""", requireNotNull(capture.request).bodyAsString())
    }

    @Test
    fun `submitSubmission stays bodiless because the endpoint declares no requestBody`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).submitSubmission("submission-1")

        val request = requireNotNull(capture.request)
        assertEquals("POST", request.method)
        assertEquals(0L, request.body?.contentLength())
    }

    /** Withdrawal declares no requestBody either, so it must not grow one (AND-91). */
    @Test
    fun `unsubmitSubmission posts bodiless to its own path`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).unsubmitSubmission("submission-1")

        val request = requireNotNull(capture.request)
        assertEquals("POST", request.method)
        assertEquals(
            "https://example.test/api/assignment-submissions/submission-1/unsubmit",
            request.url.toString(),
        )
        assertEquals(0L, request.body?.contentLength())
    }

    /**
     * `textContent` is `v.optional(string)` server-side: an absent key passes, an explicit `null`
     * fails. Clearing the answer therefore has to travel as `""`, which is what the non-null DTO
     * field enforces.
     *
     * The angle brackets leave as `\uXXXX`: Gson escapes HTML characters by default. That is a JSON
     * string escape rather than a content change — the server's parser hands `<br>` to the sanitizer
     * either way — so the assertion reads the decoded value instead of pinning Gson's style.
     */
    @Test
    fun `updateSubmission patches textContent and sends an empty string to clear it`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).updateSubmission("submission-1", UpdateSubmissionRequestDto("Jawaban<br>saya"))

        val request = requireNotNull(capture.request)
        assertEquals("PATCH", request.method)
        assertEquals("https://example.test/api/assignment-submissions/submission-1", request.url.toString())
        assertEquals(
            "Jawaban<br>saya",
            JsonParser.parseString(request.bodyAsString()).asJsonObject["textContent"].asString,
        )

        val cleared = CapturingInterceptor()
        serviceWith(cleared).updateSubmission("submission-1", UpdateSubmissionRequestDto(""))
        assertEquals("""{"textContent":""}""", requireNotNull(cleared.request).bodyAsString())
    }

    /**
     * The attachment schema is a valibot variant on `kind`, so each half must go out clean: a LINK
     * carrying `fileUrl`/`fileName` keys — even null ones — is a shape the server never validates
     * against. One nullable DTO serves both only because Gson drops nulls.
     */
    @Test
    fun `addSubmissionAttachment sends only the fields its kind declares`() = runTest {
        val fileCapture = CapturingInterceptor()
        serviceWith(fileCapture).addSubmissionAttachment(
            submissionId = "submission-1",
            body = AddAttachmentRequestDto.file(
                fileUrl = "https://school.test/api/files/temp/abc.pdf",
                fileName = "jawaban.pdf",
                fileSize = 1024,
                mimeType = "application/pdf",
            ),
        )
        val fileRequest = requireNotNull(fileCapture.request)
        assertEquals("POST", fileRequest.method)
        assertEquals(
            "https://example.test/api/assignment-submissions/submission-1/attachments",
            fileRequest.url.toString(),
        )
        assertEquals(
            """{"kind":"FILE","fileUrl":"https://school.test/api/files/temp/abc.pdf",""" +
                """"fileName":"jawaban.pdf","fileSize":1024,"mimeType":"application/pdf"}""",
            fileRequest.bodyAsString(),
        )

        val linkCapture = CapturingInterceptor()
        serviceWith(linkCapture).addSubmissionAttachment(
            submissionId = "submission-1",
            body = AddAttachmentRequestDto.link("https://drive.example/abc"),
        )
        assertEquals(
            """{"kind":"LINK","linkUrl":"https://drive.example/abc"}""",
            requireNotNull(linkCapture.request).bodyAsString(),
        )
    }

    /** Removal hangs off the attachment's own collection, not the submission's. */
    @Test
    fun `deleteSubmissionAttachment targets the top-level attachment route`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).deleteSubmissionAttachment("attachment-1")

        val request = requireNotNull(capture.request)
        assertEquals("DELETE", request.method)
        assertEquals("https://example.test/api/submission-attachments/attachment-1", request.url.toString())
    }

    /**
     * A start always names its surface (SG-253): a strict quiz refuses one that does not, and a loose
     * quiz ignores it. The code goes only when one was entered — a null is left out, not sent.
     */
    @Test
    fun `startQuizAttempt names the mobile surface and sends the code only when given`() = runTest {
        val plainCapture = CapturingInterceptor()
        serviceWith(plainCapture).startQuizAttempt("quiz-1", QuizStartRequestDto())
        val plain = requireNotNull(plainCapture.request)
        assertEquals("POST", plain.method)
        assertEquals("https://example.test/api/quizzes/quiz-1/attempts", plain.url.toString())
        assertEquals("""{"surface":"MOBILE"}""", plain.bodyAsString())

        val codeCapture = CapturingInterceptor()
        serviceWith(codeCapture).startQuizAttempt("quiz-1", QuizStartRequestDto(passcode = "ABCDEF"))
        assertEquals(
            """{"surface":"MOBILE","passcode":"ABCDEF"}""",
            requireNotNull(codeCapture.request).bodyAsString(),
        )
    }

    @Test
    fun `the integrity token goes in the start body only when there is one`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).startQuizAttempt("quiz-1", QuizStartRequestDto(integrityToken = "token-1"))
        assertEquals(
            """{"surface":"MOBILE","integrityToken":"token-1"}""",
            requireNotNull(capture.request).bodyAsString(),
        )
    }

    /** The four attempt routes name the phone in one header, and leave it out when there is none to name (SG-731). */
    @Test
    fun `a one-device quiz names the phone in the start body and in the attempt routes' header`() = runTest {
        suspend fun sent(call: suspend LmsApiService.() -> Unit): Request {
            val capture = CapturingInterceptor()
            serviceWith(capture).call()
            return requireNotNull(capture.request)
        }
        val report = AppSwitchReportBody("report-1")
        val answers = QuizAutosaveRequestDto(emptyList())

        assertEquals(
            """{"surface":"MOBILE","deviceId":"phone-a"}""",
            sent { startQuizAttempt("quiz-1", QuizStartRequestDto(deviceId = "phone-a")) }.bodyAsString(),
        )
        assertEquals("phone-a", sent { getQuizAttempt("attempt-1", "phone-a") }.header("x-device-id"))
        assertEquals("phone-a", sent { saveQuizAnswers("attempt-1", answers, "phone-a") }.header("x-device-id"))
        assertEquals("phone-a", sent { submitQuizAttempt("attempt-1", "phone-a") }.header("x-device-id"))
        assertEquals("phone-a", sent { reportQuizAppSwitch("attempt-1", report, "phone-a") }.header("x-device-id"))

        assertEquals(null, sent { getQuizAttempt("attempt-1") }.header("x-device-id"))
        assertEquals(null, sent { saveQuizAnswers("attempt-1", answers) }.header("x-device-id"))
        assertEquals(null, sent { submitQuizAttempt("attempt-1") }.header("x-device-id"))
        assertEquals(null, sent { reportQuizAppSwitch("attempt-1", report) }.header("x-device-id"))
    }

    /** Both ends of the position go or neither does: a quiz with the setting off sends the plain start (SG-733). */
    @Test
    fun `the position goes in the start body and in the location report, with the phone's header`() = runTest {
        val startCapture = CapturingInterceptor()
        serviceWith(startCapture).startQuizAttempt("quiz-1", QuizStartRequestDto(latitude = -0.5, longitude = 117.1))
        assertEquals(
            """{"surface":"MOBILE","latitude":-0.5,"longitude":117.1}""",
            requireNotNull(startCapture.request).bodyAsString(),
        )

        val reportCapture = CapturingInterceptor()
        serviceWith(reportCapture).reportQuizLocation("attempt-1", QuizAttemptLocationRequestDto(-0.5, 117.1), "phone-a")
        val report = requireNotNull(reportCapture.request)
        assertEquals("POST", report.method)
        assertEquals("https://example.test/api/quiz-attempts/attempt-1/location", report.url.toString())
        assertEquals("""{"latitude":-0.5,"longitude":117.1}""", report.bodyAsString())
        assertEquals("phone-a", report.header("x-device-id"))
    }

    /** Submit declares no requestBody (AND-81); the app-switch report carries only its reportId (SG-307). */
    @Test
    fun `submitQuizAttempt stays bodiless and reportQuizAppSwitch sends only its reportId`() = runTest {
        val switchCapture = CapturingInterceptor()
        serviceWith(switchCapture).reportQuizAppSwitch("attempt-1", AppSwitchReportBody("report-1"))
        val switch = requireNotNull(switchCapture.request)
        assertEquals("POST", switch.method)
        assertEquals("https://example.test/api/quiz-attempts/attempt-1/app-switch", switch.url.toString())
        assertEquals("""{"reportId":"report-1"}""", switch.bodyAsString())

        val submitCapture = CapturingInterceptor()
        serviceWith(submitCapture).submitQuizAttempt("attempt-1")
        val submit = requireNotNull(submitCapture.request)
        assertEquals("POST", submit.method)
        assertEquals("https://example.test/api/quiz-attempts/attempt-1/submit", submit.url.toString())
        assertEquals(0L, submit.body?.contentLength())
    }

    /**
     * Autosave is a PATCH whose per-type `response` must reach the server as a JSON *object*, and
     * whose `isFlagged` must always be present — the server treats an omitted flag as "leave the
     * stored one alone", so clearing a mark would silently never persist.
     */
    @Test
    fun `saveQuizAnswers sends the per-type response object and an explicit isFlagged`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).saveQuizAnswers(
            attemptId = "attempt-1",
            body = QuizAutosaveRequestDto(
                answers = listOf(
                    QuizAnswerSaveDto(
                        quizQuestionId = "qq1",
                        response = QuestionMappers.toAnswerResponseDto(AnswerResponse.SingleChoice("a")),
                        isFlagged = false,
                    ),
                    // An unanswered question still serializes to `{}` — a valid record, which is what
                    // the server's `v.record(...)` needs to see rather than a missing key.
                    QuizAnswerSaveDto(
                        quizQuestionId = "qq2",
                        response = QuestionMappers.toAnswerResponseDto(AnswerResponse.SingleChoice(null)),
                        isFlagged = true,
                    ),
                ),
            ),
        )

        val request = requireNotNull(capture.request)
        assertEquals("PATCH", request.method)
        assertEquals("https://example.test/api/quiz-attempts/attempt-1", request.url.toString())
        assertEquals(
            """{"answers":[""" +
                """{"quizQuestionId":"qq1","response":{"selected":"a"},"isFlagged":false},""" +
                """{"quizQuestionId":"qq2","response":{},"isFlagged":true}]}""",
            request.bodyAsString(),
        )
    }
}
