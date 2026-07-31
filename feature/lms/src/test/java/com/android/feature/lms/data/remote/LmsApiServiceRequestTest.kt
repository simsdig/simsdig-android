package com.android.feature.lms.data.remote

import com.android.feature.lms.data.remote.dto.CreateSubmissionRequestDto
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
 * Guards the wire shape of the submission write flow against the OpenAPI contract.
 *
 * `POST /assignments/{id}/submissions` declares an `application/json` requestBody, so it MUST go out
 * with a JSON body and a `Content-Type` — a bodiless Retrofit `@POST` sends `Content-Length: 0` and
 * no content type, which the server's JSON validator answers with a 500 (AND-62). `POST
 * /assignment-submissions/{id}/submit` declares no requestBody, so it must stay bodiless.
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

    private fun serviceWith(capture: CapturingInterceptor): LmsApiService =
        Retrofit.Builder()
            .baseUrl("https://example.test/")
            .client(OkHttpClient.Builder().addInterceptor(capture).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LmsApiService::class.java)

    private fun Request.bodyAsString(): String =
        Buffer().also { body?.writeTo(it) }.readUtf8()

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
}
