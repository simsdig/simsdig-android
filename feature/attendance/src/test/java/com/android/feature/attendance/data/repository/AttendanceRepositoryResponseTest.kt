package com.android.feature.attendance.data.repository

import com.android.core.common.Resource
import com.android.feature.attendance.CHECK_IN_AT
import com.android.feature.attendance.SERVER_TIME
import com.android.feature.attendance.TODAY
import com.android.feature.attendance.attendanceRepository
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecapDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecapResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSlotDto
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/**
 * What each of the four calls does with an answer that actually arrived.
 *
 * `AttendanceRepositoryFailureTest` covers the exceptions; everything here is a response the server
 * genuinely sent — a refusal, an empty envelope, a body whose `success` is false, a payload the
 * mapper cannot use — plus the success paths those branches guard.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceRepositoryResponseTest {

    private val apiService = mockk<AttendanceApiService>()
    private val repository = attendanceRepository(apiService)

    @Before
    fun setUp() = silenceAndroidLog()

    @After
    fun tearDown() = unmockkAll()

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaTypeOrNull())

    private fun punchRequest() = AttendancePunchRequest(
        slotId = "slot-1",
        latitude = -0.5,
        longitude = 117.15,
        clientRequestId = "req-1"
    )

    private fun configBody() = AttendanceConfigResponse(
        success = true,
        result = AttendanceConfigDto(
            serverTime = SERVER_TIME,
            timeZone = "Asia/Makassar",
            slots = listOf(AttendanceSlotDto(slotId = "slot-1", code = "DAILY", state = "CHECK_IN"))
        )
    )

    // ---- a refusal the server explained ----

    /**
     * `errors[]` is where the API puts the reason a request was rejected, and reading only `message`
     * delivered every validation failure as "Terjadi kesalahan: 422" with nothing to act on and
     * nothing to report. The registry code is what makes a screenshot a diagnosis (AND-95).
     */
    @Test
    fun `a refusal is reported in the server's own words, with its registry code`() = runTest {
        coEvery { apiService.checkIn(any()) } returns Response.error(
            422,
            errorBody(
                """{"message":"Unprocessable Entity","errors":[{"code":"E-170012","field":"_root",""" +
                    """"message":"Foto wajib untuk alasan ini."}]}"""
            )
        )

        val result = repository.checkIn(punchRequest())

        assertTrue(result is Resource.Error)
        assertEquals("Foto wajib untuk alasan ini. (E-170012)", result.message)
    }

    /**
     * A refused punch is not a connectivity problem, and the ViewModel keys its offline queue on
     * exactly this flag: queueing a 422 would replay it forever against a server that will refuse it
     * every time.
     */
    @Test
    fun `a refused punch is not offline, so nothing queues it`() = runTest {
        coEvery { apiService.checkOut(any()) } returns Response.error(422, errorBody("""{"message":"Unprocessable Entity"}"""))

        val result = repository.checkOut(punchRequest())

        assertTrue(result is Resource.Error)
        assertFalse((result as Resource.Error).isOffline)
    }

    /** Only the IOException path queues, and it does say so. */
    @Test
    fun `a punch that never reached the server is the one marked offline`() = runTest {
        coEvery { apiService.checkIn(any()) } throws IOException("unreachable")

        val result = repository.checkIn(punchRequest())

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).isOffline)
        assertEquals(ErrorMessages.CONNECTION_ERROR, result.message)
    }

    /** A body that says nothing usable falls back to the status, rather than rendering blank. */
    @Test
    fun `a failure with no envelope at all falls back to the status code`() = runTest {
        coEvery { apiService.getConfig() } returns Response.error(503, errorBody("<html>Service Unavailable</html>"))

        val result = repository.getConfig()

        assertEquals("Terjadi kesalahan: 503", (result as Resource.Error).message)
    }

    // ---- the shapes a 2xx can still be useless in ----

    @Test
    fun `a 2xx with no body at all is reported as no data`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success<AttendanceConfigResponse>(null)

        assertEquals(ErrorMessages.EMPTY_RESPONSE, (repository.getConfig() as Resource.Error).message)
    }

    @Test
    fun `a body whose success flag is false is reported in its own words`() = runTest {
        coEvery { apiService.getHistory(any(), any(), any(), any()) } returns Response.success(
            AttendanceRecordListResponse(success = false, message = "Rentang tanggal tidak valid")
        )

        val result = repository.getHistory(page = 1, limit = 10, from = TODAY, to = TODAY)

        assertEquals("Rentang tanggal tidak valid", (result as Resource.Error).message)
    }

    @Test
    fun `a success the mapper cannot make sense of is a parse failure, not a crash`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(AttendanceConfigResponse(success = true, result = null))

        assertEquals(ErrorMessages.PARSE_ERROR, (repository.getConfig() as Resource.Error).message)

        coEvery { apiService.checkIn(any()) } returns Response.success(AttendanceRecordResponse(success = true, result = null))

        assertEquals(ErrorMessages.PARSE_ERROR, (repository.checkIn(punchRequest()) as Resource.Error).message)

        coEvery { apiService.getRecap(any(), any()) } returns Response.success(
            AttendanceRecapResponse(success = true, result = AttendanceRecapDto(from = null, to = TODAY))
        )

        assertEquals(ErrorMessages.PARSE_ERROR, (repository.getRecap(TODAY, TODAY) as Resource.Error).message)
    }

    // ---- and the answers that are actually usable ----

    @Test
    fun `a config that arrives intact reaches the domain`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody())

        val result = repository.getConfig()

        assertTrue(result is Resource.Success)
        assertEquals("Asia/Makassar", result.data?.timeZone)
        assertEquals(SlotState.CHECK_IN, result.data?.slots?.single()?.state)
    }

    @Test
    fun `a punch that landed comes back as the day it wrote`() = runTest {
        coEvery { apiService.checkIn(any()) } returns Response.success(
            AttendanceRecordResponse(
                success = true,
                result = AttendanceRecordDto(
                    id = "record-1",
                    date = TODAY,
                    slotId = "slot-1",
                    outcome = "PRESENT",
                    checkInAt = CHECK_IN_AT,
                    isLate = true,
                    lateMinutes = 12
                )
            )
        )

        val result = repository.checkIn(punchRequest())

        assertTrue(result is Resource.Success)
        assertEquals(AttendanceOutcome.PRESENT, result.data?.outcome)
        assertEquals(12, result.data?.lateMinutes)
        assertEquals(CHECK_IN_AT, result.data?.checkInAt)
    }

    @Test
    fun `a departure goes to its own endpoint`() = runTest {
        coEvery { apiService.checkOut(any()) } returns Response.success(
            AttendanceRecordResponse(
                success = true,
                result = AttendanceRecordDto(id = "record-1", date = TODAY, slotId = "slot-1", outcome = "PRESENT")
            )
        )

        assertTrue(repository.checkOut(punchRequest()) is Resource.Success)
        coVerify(exactly = 1) { apiService.checkOut(any()) }
        coVerify(exactly = 0) { apiService.checkIn(any()) }
    }

    @Test
    fun `a history page is mapped row by row, and a row with no id is dropped`() = runTest {
        coEvery { apiService.getHistory(any(), any(), any(), any()) } returns Response.success(
            AttendanceRecordListResponse(
                success = true,
                result = listOf(
                    AttendanceRecordDto(id = "record-1", date = TODAY, slotId = "slot-1", outcome = "PRESENT"),
                    AttendanceRecordDto(id = null, date = TODAY, slotId = "slot-1", outcome = "PRESENT")
                )
            )
        )

        val result = repository.getHistory(page = 2, limit = 10, from = TODAY, to = TODAY)

        assertEquals(listOf("record-1"), result.data?.map { it.id })
        coVerify { apiService.getHistory(2, 10, TODAY, TODAY) }
    }

    @Test
    fun `a recap arrives as the totals it counted`() = runTest {
        coEvery { apiService.getRecap(any(), any()) } returns Response.success(
            AttendanceRecapResponse(
                success = true,
                result = AttendanceRecapDto(
                    from = "2026-07-01",
                    to = "2026-07-31",
                    present = 18,
                    sick = 2,
                    excused = 1,
                    late = 3,
                    total = 21
                )
            )
        )

        val result = repository.getRecap("2026-07-01", "2026-07-31")

        assertTrue(result is Resource.Success)
        assertEquals(18, result.data?.count(AttendanceOutcome.PRESENT))
        // Sakit and Izin are two statuses now (SG-104), not one PERMIT bucket.
        assertEquals(2, result.data?.count(AttendanceOutcome.SICK))
        assertEquals(1, result.data?.count(AttendanceOutcome.EXCUSED))
        // Absent from the payload rather than zero on the wire, and it has to read as zero either way.
        assertEquals(0, result.data?.count(AttendanceOutcome.ABSENT))
    }

    // ---- how hard it tries ----

    /**
     * `retryWithBackoff` catches `IOException` alone. A 500 is an answer, not a dropped packet, so
     * asking twice would only double the wait before saying the same thing.
     */
    @Test
    fun `a server error is asked once, an unreachable server twice`() = runTest {
        coEvery { apiService.getConfig() } returns Response.error(500, errorBody("""{"message":"Internal Server Error"}"""))

        repository.getConfig()

        coVerify(exactly = 1) { apiService.getConfig() }

        coEvery { apiService.getRecap(any(), any()) } throws IOException("unreachable")

        repository.getRecap(TODAY, TODAY)

        coVerify(exactly = 2) { apiService.getRecap(any(), any()) }
    }
}
