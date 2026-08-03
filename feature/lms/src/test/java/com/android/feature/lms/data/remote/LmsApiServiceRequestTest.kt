package com.android.feature.lms.data.remote

import com.android.core.question.data.QuestionMappers
import com.android.core.question.model.AnswerResponse
import com.android.feature.lms.data.remote.dto.CreateSubmissionRequestDto
import com.android.feature.lms.data.remote.dto.QuizAnswerSaveDto
import com.android.feature.lms.data.remote.dto.QuizAutosaveRequestDto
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
 * /assignment-submissions/{id}/submit` declares no requestBody, so it must stay bodiless. `GET
 * /courses` is paginated and must pin its page size (AND-84).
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

    /** Both quiz-attempt POSTs declare no requestBody, unlike the assignment one above (AND-81). */
    @Test
    fun `startQuizAttempt and submitQuizAttempt stay bodiless`() = runTest {
        val startCapture = CapturingInterceptor()
        serviceWith(startCapture).startQuizAttempt("quiz-1")
        val start = requireNotNull(startCapture.request)
        assertEquals("POST", start.method)
        assertEquals("https://example.test/api/quizzes/quiz-1/attempts", start.url.toString())
        assertEquals(0L, start.body?.contentLength())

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
