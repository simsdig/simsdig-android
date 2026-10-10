package com.android.feature.attendance.data.repository

import com.android.core.common.Resource
import com.android.feature.attendance.attendanceRepository
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceSubmissionRequestDto
import com.android.feature.attendance.data.remote.dto.PeriodicTapCoverageDto
import com.android.feature.attendance.data.remote.dto.PeriodicTapRequestDto
import com.android.feature.attendance.data.remote.dto.PeriodicTapResponse
import com.android.feature.attendance.data.remote.dto.PeriodicTapResultDto
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceSubmissionRequest
import com.android.feature.attendance.domain.model.PeriodicTapRequest
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.unmockkAll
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

/** The three routes SG-108 adds: filing an own status, withdrawing it, and the periodic tap. */
class AttendanceRepositoryV2Test {

    private val apiService = mockk<AttendanceApiService>()
    private val repository = attendanceRepository(apiService)

    @Before
    fun setUp() = silenceAndroidLog()

    @After
    fun tearDown() = unmockkAll()

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaTypeOrNull())

    private val sick = AttendanceSubmissionRequest(
        status = AttendanceOutcome.SICK,
        from = "2026-09-28",
        to = "2026-09-30",
        photoKey = "core/temp/ATTENDANCE/user.1/surat.jpg",
        note = "Demam"
    )

    // ---- submitting ----

    @Test
    fun `a submission answers the days the server actually filled`() = runTest {
        val sent = slot<AttendanceSubmissionRequestDto>()
        coEvery { apiService.submit(capture(sent)) } returns Response.success(
            AttendanceRecordListResponse(
                success = true,
                result = listOf(
                    AttendanceRecordDto(id = "r1", date = "2026-09-28", slotId = "g1", outcome = "SICK", statusSource = "SELF"),
                    AttendanceRecordDto(id = "r2", date = "2026-09-30", slotId = "g1", outcome = "SICK", statusSource = "SELF")
                )
            )
        )

        val result = repository.submit(sick)

        assertTrue(result is Resource.Success)
        assertEquals(listOf("2026-09-28", "2026-09-30"), result.data?.map { it.date })
        assertEquals(StatusSource.SELF, result.data?.first()?.statusSource)
        assertEquals("SICK", sent.captured.status)
        assertEquals("core/temp/ATTENDANCE/user.1/surat.jpg", sent.captured.photoKey)
    }

    @Test
    fun `a refused submission is reported in the server's words`() = runTest {
        coEvery { apiService.submit(any()) } returns Response.error(
            422,
            errorBody(
                """{"message":"Unprocessable Entity","errors":[{"code":"E-170051","field":"from",""" +
                    """"message":"Pengajuan hanya untuk hari ini dan tanggal ke depan."}]}"""
            )
        )

        val result = repository.submit(sick)

        assertTrue(result is Resource.Error)
        assertEquals("Pengajuan hanya untuk hari ini dan tanggal ke depan. (E-170051)", result.message)
        assertFalse((result as Resource.Error).isOffline)
    }

    /** A submission carries no idempotency key, so a dropped connection is not retried behind the reader's back. */
    @Test
    fun `a submission that loses its connection is not retried`() = runTest {
        coEvery { apiService.submit(any()) } throws IOException("reset")

        val result = repository.submit(sick)

        assertTrue((result as Resource.Error).isOffline)
        coVerify(exactly = 1) { apiService.submit(any()) }
    }

    // ---- withdrawing ----

    @Test
    fun `a withdrawal answers 204 with nothing to read`() = runTest {
        coEvery { apiService.cancelSubmission("2026-09-29") } returns Response.success(204, Unit)

        val result = repository.cancelSubmission("2026-09-29")

        assertTrue(result is Resource.Success)
    }

    @Test
    fun `a withdrawal of a date that has passed is refused in the server's words`() = runTest {
        coEvery { apiService.cancelSubmission(any()) } returns Response.error(
            422,
            errorBody(
                """{"message":"Unprocessable Entity","errors":[{"code":"E-170057","field":"date",""" +
                    """"message":"Tanggal sudah lewat."}]}"""
            )
        )

        val result = repository.cancelSubmission("2026-09-01")

        assertEquals("Tanggal sudah lewat. (E-170057)", result.message)
    }

    @Test
    fun `a withdrawal that loses its connection is not sent again`() = runTest {
        // A DELETE that landed and lost its answer would be retried into E-170056.
        coEvery { apiService.cancelSubmission(any()) } throws IOException("connection reset")

        val result = repository.cancelSubmission("2026-09-29")

        assertTrue(result is Resource.Error && result.isOffline)
        coVerify(exactly = 1) { apiService.cancelSubmission("2026-09-29") }
    }

    // ---- the periodic tap ----

    private val tap = PeriodicTapRequest(slotId = "g1", latitude = -0.5, longitude = 117.15, clientRequestId = "tap-1")

    @Test
    fun `a periodic tap answers its time and the coverage`() = runTest {
        val sent = slot<PeriodicTapRequestDto>()
        coEvery { apiService.periodicTap(capture(sent)) } returns Response.success(
            PeriodicTapResponse(
                success = true,
                result = PeriodicTapResultDto(
                    occurredAt = "2026-09-25T01:40:00Z",
                    alreadyRecorded = false,
                    coverage = PeriodicTapCoverageDto(required = 16, met = 4)
                )
            )
        )

        val result = repository.periodicTap(tap)

        assertEquals(4, result.data?.metPeriods)
        assertEquals(16, result.data?.requiredPeriods)
        assertEquals("tap-1", sent.captured.clientRequestId)
    }

    @Test
    fun `a periodic tap on a schedule that asks for none is refused in the server's words`() = runTest {
        // What every periodic tap gets today, until the server stores the interval (Core spec, Known gaps).
        coEvery { apiService.periodicTap(any()) } returns Response.error(
            422,
            errorBody(
                """{"message":"Unprocessable Entity","errors":[{"code":"E-170070","field":"_root",""" +
                    """"message":"Jadwal ini tidak meminta tap berkala."}]}"""
            )
        )

        val result = repository.periodicTap(tap)

        assertEquals("Jadwal ini tidak meminta tap berkala. (E-170070)", result.message)
    }

    @Test
    fun `a periodic tap that cannot reach the server says so rather than queueing`() = runTest {
        coEvery { apiService.periodicTap(any()) } throws IOException("no route")

        val result = repository.periodicTap(tap)

        assertTrue((result as Resource.Error).isOffline)
    }
}
