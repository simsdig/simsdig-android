package com.android.core.network

import com.android.core.common.time.ServerClock
import io.mockk.every
import io.mockk.mockk
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class ServerTimeInterceptorTest {

    private val clock = ServerClock(elapsedRealtime = { 0L }, wallClock = { DEVICE_TIME })
    private val interceptor = ServerTimeInterceptor(clock)

    @Test
    fun `a response's Date header sets the server clock`() {
        send(date = "Wed, 04 Nov 2026 05:01:38 GMT")

        assertEquals(Instant.parse("2026-11-04T05:01:38Z"), clock.now())
    }

    @Test
    fun `an error response still carries the server's time`() {
        send(date = "Wed, 04 Nov 2026 05:01:38 GMT", code = 401)

        assertEquals(Instant.parse("2026-11-04T05:01:38Z"), clock.now())
    }

    @Test
    fun `a response without a Date header leaves the device clock in charge`() {
        send(date = null)

        assertEquals(Instant.ofEpochMilli(DEVICE_TIME), clock.now())
    }

    @Test
    fun `an unreadable Date header is ignored`() {
        send(date = "kemarin")

        assertEquals(Instant.ofEpochMilli(DEVICE_TIME), clock.now())
    }

    private fun send(date: String?, code: Int = 200) {
        val request = Request.Builder().url(URL).build()
        val chain = mockk<Interceptor.Chain>()
        every { chain.request() } returns request
        every { chain.proceed(request) } returns response(request, date, code)

        interceptor.intercept(chain)
    }

    private fun response(request: Request, date: String?, code: Int): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("")
        .apply { if (date != null) header("Date", date) }
        .body("".toResponseBody(null))
        .build()

    private companion object {
        const val URL = "https://sims.sman1samarinda.sch.id/api/exam-attempts/attempt-1"
        const val DEVICE_TIME = 1_793_000_123_000L
    }
}
