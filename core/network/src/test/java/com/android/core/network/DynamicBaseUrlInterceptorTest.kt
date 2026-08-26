package com.android.core.network

import com.android.core.common.SchoolProvider
import com.android.core.common.session.AuthPreferences
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Test

/**
 * The production BASE_URL is a `localhost` placeholder, so a request that misses the host rewrite
 * does not fail loudly — it fails as a connection error against the device itself, which reaches
 * the user as "Masalah Koneksi Internet" on a perfectly valid session. These pin the fallback that
 * keeps that from happening when [SchoolProvider] is empty because the process was restarted behind
 * the user's back (restored back stack, or a WorkManager replay in a fresh process).
 *
 * The rewrite itself runs in both flavors, but these assertions are written against the production
 * BASE_URL (`localhost`) and the production host, so they are skipped on development.
 */
class DynamicBaseUrlInterceptorTest {

    private val authPreferences = mockk<AuthPreferences>()
    private val interceptor = DynamicBaseUrlInterceptor(authPreferences)

    @Before
    fun assumeProductionFlavor() {
        assumeFalse(BuildConfig.IS_DEVELOPMENT)
    }

    // The provider is a process-wide singleton — a value left behind would leak into the next test.
    @Before
    @After
    fun clearProvider() {
        SchoolProvider.setCurrentBaseUrl(null)
    }

    @Test
    fun `restores the school host from disk when the provider was lost with the process`() {
        coEvery { authPreferences.getBaseUrl() } returns SIMS

        val sent = send("${BuildConfig.BASE_URL}api/attendance/me/config")

        assertEquals("sims.sman1samarinda.sch.id", sent.url.host)
    }

    @Test
    fun `seeds the provider so later requests are served from memory`() {
        coEvery { authPreferences.getBaseUrl() } returns SIMS

        send("${BuildConfig.BASE_URL}api/users/me")
        send("${BuildConfig.BASE_URL}api/users/me")

        assertEquals(SIMS, SchoolProvider.getCurrentBaseUrl())
        coVerify(exactly = 1) { authPreferences.getBaseUrl() }
    }

    @Test
    fun `leaves the request alone when no school has been saved`() {
        coEvery { authPreferences.getBaseUrl() } returns null

        val sent = send("${BuildConfig.BASE_URL}api/users/me")

        assertEquals("localhost", sent.url.host)
    }

    @Test
    fun `does not read disk while the provider still holds a school`() {
        SchoolProvider.setCurrentBaseUrl(SIMS)

        val sent = send("${BuildConfig.BASE_URL}api/users/me")

        assertEquals("sims.sman1samarinda.sch.id", sent.url.host)
        coVerify(exactly = 0) { authPreferences.getBaseUrl() }
    }

    @Test
    fun `leaves a request that already points somewhere else untouched`() {
        SchoolProvider.setCurrentBaseUrl(SIMS)

        val sent = send("https://cdn01-sgp.janjianaja.net/core/profile/photo.webp")

        assertEquals("cdn01-sgp.janjianaja.net", sent.url.host)
    }

    /** Runs one request through the interceptor and returns what it forwarded down the chain. */
    private fun send(url: String): Request {
        val request = Request.Builder().url(url).build()
        val forwarded = slot<Request>()
        val chain = mockk<Interceptor.Chain>()

        every { chain.request() } returns request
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
        const val SIMS = "https://sims.sman1samarinda.sch.id/"
    }
}
