package com.android.core.network

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Left to itself, OkHttp names the library on every request and Core's audit trail records the
 * official app as a bot. These pin that the header actually goes out, and that it is the one thing
 * `BridgeInterceptor` checks for before filling in `okhttp/4.x` of its own.
 */
class UserAgentInterceptorTest {

    private val interceptor = UserAgentInterceptor(USER_AGENT)

    @Test
    fun `names the app on a request that carries no user-agent`() {
        val sent = send(Request.Builder().url(URL))

        assertEquals(USER_AGENT, sent.header("User-Agent"))
    }

    @Test
    fun `leaves a caller that already named itself alone`() {
        val sent = send(Request.Builder().url(URL).header("User-Agent", "something/1.0"))

        assertEquals("something/1.0", sent.header("User-Agent"))
    }

    @Test
    fun `sets exactly one user-agent, so nothing downstream sees two`() {
        val sent = send(Request.Builder().url(URL))

        assertEquals(listOf(USER_AGENT), sent.headers.values("User-Agent"))
    }

    /** Runs one request through the interceptor and returns what it forwarded down the chain. */
    private fun send(builder: Request.Builder): Request {
        val forwarded = slot<Request>()
        val chain = mockk<Interceptor.Chain>()

        every { chain.request() } returns builder.build()
        every { chain.proceed(capture(forwarded)) } answers { response(forwarded.captured) }

        interceptor.intercept(chain)
        return forwarded.captured
    }

    private fun response(request: Request) = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .body("".toResponseBody(null))
        .build()

    private companion object {
        const val URL = "https://sims.sman1samarinda.sch.id/api/users/me"
        const val USER_AGENT = "SIMSDIG/2.0.2 (Android 16; SM-A546E; com.simsdig.app) okhttp/4.12.0"
    }
}
