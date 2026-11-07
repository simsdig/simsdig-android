package com.android.feature.attendance.data.repository

import android.util.Log
import com.android.core.common.Resource
import com.android.feature.attendance.attendanceRepository
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * How a failed attendance call is reported, and how long it takes to say so.
 *
 * Every failure below is an `IOException`, and they used to share one sentence: "Masalah koneksi
 * internet". A server that answers slowly told the reader their own internet was broken — sending
 * them to re-check the one thing that was already fine — and it took ~93 seconds of retries to do
 * it (three attempts against the shared 30-second sockets).
 */
@OptIn(ExperimentalCoroutinesApi::class) // testScheduler.currentTime, for the backoff assertion
class AttendanceRepositoryFailureTest {

    private val apiService = mockk<AttendanceApiService>()
    private val repository = attendanceRepository(apiService)

    /**
     * `AttendanceMapper` logs what it saw when a payload is unusual, and `android.util.Log` is a
     * throwing stub on the JVM test classpath — so a mapper that succeeds would fail the test at the
     * diagnostic rather than at the assertion.
     */
    @Before
    fun silenceAndroidLog() {
        mockkStatic(Log::class)
        every { Log.i(any(), any<String>()) } returns 0
        every { Log.w(any(), any<String>()) } returns 0
        every { Log.e(any(), any<String>()) } returns 0
    }

    private fun punchRequest() = AttendancePunchRequest(
        slotId = "slot-1",
        latitude = -0.5,
        longitude = 117.1,
        clientRequestId = "req-1"
    )

    @Test
    fun `a timed-out config names the slow server, not the reader's internet`() = runTest {
        coEvery { apiService.getConfig() } throws SocketTimeoutException("timeout")

        val result = repository.getConfig()

        assertTrue(result is Resource.Error)
        assertEquals(ErrorMessages.TIMEOUT_ERROR, (result as Resource.Error).message)
    }

    @Test
    fun `a genuinely unreachable server still reports the connection`() = runTest {
        coEvery { apiService.getConfig() } throws IOException("unreachable")

        val result = repository.getConfig()

        assertTrue(result is Resource.Error)
        assertEquals(ErrorMessages.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    @Test
    fun `the recap and history separate the two the same way`() = runTest {
        coEvery { apiService.getRecap(any(), any()) } throws SocketTimeoutException("timeout")
        coEvery { apiService.getHistory(any(), any(), any(), any()) } throws IOException("unreachable")

        val recap = repository.getRecap(from = "2026-08-01", to = "2026-08-31")
        val history = repository.getHistory(page = 1, limit = 5, from = null, to = null)

        assertEquals(ErrorMessages.TIMEOUT_ERROR, (recap as Resource.Error).message)
        assertEquals(ErrorMessages.CONNECTION_ERROR, (history as Resource.Error).message)
    }

    /**
     * The one call that must NOT gain a timeout branch: a punch that timed out may already have
     * landed, and only the offline queue — which replays under the same `clientRequestId` — can
     * settle that safely. A nicer sentence here would cost a punch that would otherwise be recorded.
     */
    @Test
    fun `a timed-out punch is queued offline rather than reported as a timeout`() = runTest {
        coEvery { apiService.checkIn(any()) } throws SocketTimeoutException("timeout")

        val result = repository.checkIn(punchRequest())

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).isOffline)
        assertEquals(ErrorMessages.CONNECTION_ERROR, result.message)
    }

    /**
     * Two attempts and one backoff — not three attempts and two backoffs.
     *
     * `runTest` runs the backoff on virtual time, so the assertion is on the schedule rather than on
     * the wall clock: one 1000 ms wait means exactly one retry happened.
     */
    @Test
    fun `a failing read is attempted twice, with a single backoff`() = runTest {
        coEvery { apiService.getConfig() } throws IOException("unreachable")

        val startedAt = testScheduler.currentTime
        repository.getConfig()

        coVerify(exactly = 2) { apiService.getConfig() }
        assertEquals(1000L, testScheduler.currentTime - startedAt)
    }

    /** The dropped-packet case the retry actually exists for: attempt one fails, attempt two lands. */
    @Test
    fun `a second attempt that lands is a success, not an error`() = runTest {
        var attempts = 0
        coEvery { apiService.getConfig() } answers {
            attempts++
            if (attempts == 1) throw IOException("first attempt drops")
            Response.success(
                AttendanceConfigResponse(
                    success = true,
                    result = AttendanceConfigDto(
                        serverTime = "2026-08-06T07:00:00Z",
                        timeZone = "Asia/Makassar",
                        zones = emptyList(),
                        slots = emptyList(),
                        submittableStatuses = emptyList()
                    )
                )
            )
        }

        val result = repository.getConfig()

        assertEquals(2, attempts)
        assertTrue(result is Resource.Success)
        assertFalse(result is Resource.Error)
    }

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaType())

    private val envelope = """{"success":false,"errors":[{"code":"E-170080","message":"Hari presensi sudah berakhir."}]}"""

    @Test
    fun `a punch Core turns down with its envelope is marked refused with the code`() = runTest {
        coEvery { apiService.checkIn(any()) } returns Response.error(422, errorBody(envelope))

        val result = repository.checkIn(punchRequest()) as Resource.Error

        assertTrue(result.isRefused)
        assertEquals("E-170080", result.code)
        assertFalse(result.isOffline)
    }

    @Test
    fun `a punch that meets a server failure is not marked refused`() = runTest {
        coEvery { apiService.checkIn(any()) } returns Response.error(503, errorBody(envelope))

        val result = repository.checkIn(punchRequest()) as Resource.Error

        assertFalse(result.isRefused)
    }

    @Test
    fun `a punch that meets a bare 4xx from a captive portal is not marked refused`() = runTest {
        coEvery { apiService.checkOut(any()) } returns Response.error(403, "<html>Login</html>".toResponseBody(null))

        val result = repository.checkOut(punchRequest()) as Resource.Error

        assertFalse(result.isRefused)
    }

    @Test
    fun `a punch sent on a dead session is marked unauthorized`() = runTest {
        coEvery { apiService.checkIn(any()) } returns Response.error(401, errorBody(envelope))

        val result = repository.checkIn(punchRequest()) as Resource.Error

        assertTrue(result.isUnauthorized)
    }
}
