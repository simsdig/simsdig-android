package com.android.feature.attendance.data.repository

import com.android.core.common.Resource
import com.android.feature.attendance.attendanceRepository
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.dto.AttendanceExportRowsResponse
import com.android.feature.attendance.data.remote.dto.AttendancePersonalExportDto
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.time.YearMonth

/** `/me/export/rows`: the month asked for, and each way the answer can fail to be a month. */
class AttendanceRepositoryExportTest {

    private val apiService = mockk<AttendanceApiService>()
    private val repository = attendanceRepository(apiService)

    @Before
    fun setUp() = silenceAndroidLog()

    @After
    fun tearDown() = unmockkAll()

    @Test
    fun `the month is asked for as YYYY-MM and its rows come back`() = runTest {
        coEvery { apiService.getExportRows(any()) } returns Response.success(
            AttendanceExportRowsResponse(
                success = true,
                result = AttendancePersonalExportDto(from = "2026-09-01", to = "2026-09-30", days = emptyList())
            )
        )

        val result = repository.getExportRows(YearMonth.of(2026, 9))

        coVerify { apiService.getExportRows("2026-09") }
        assertTrue(result is Resource.Success)
        assertEquals("2026-09-30", (result as Resource.Success).data?.to)
    }

    @Test
    fun `a month with no day for the caller says so in the server's words`() = runTest {
        coEvery { apiService.getExportRows(any()) } returns Response.error(
            404,
            """{"message":"Not Found","errors":[{"code":"E-170032","field":"_root","message":"Tidak ada data presensi pada periode ini."}]}"""
                .toResponseBody("application/json".toMediaTypeOrNull())
        )

        val result = repository.getExportRows(YearMonth.of(2026, 9))

        assertEquals("Tidak ada data presensi pada periode ini. (E-170032)", (result as Resource.Error).message)
    }

    @Test
    fun `an empty body, a refused envelope and an unusable result are each an error`() = runTest {
        coEvery { apiService.getExportRows(any()) } returns Response.success(null)
        assertEquals(ErrorMessages.EMPTY_RESPONSE, repository.getExportRows(YearMonth.of(2026, 9)).message)

        coEvery { apiService.getExportRows(any()) } returns Response.success(AttendanceExportRowsResponse(success = false, message = "Ditolak"))
        assertEquals("Ditolak", repository.getExportRows(YearMonth.of(2026, 9)).message)

        coEvery { apiService.getExportRows(any()) } returns Response.success(AttendanceExportRowsResponse(success = true))
        assertEquals(ErrorMessages.PARSE_ERROR, repository.getExportRows(YearMonth.of(2026, 9)).message)
    }

    @Test
    fun `no connection is tagged offline`() = runTest {
        coEvery { apiService.getExportRows(any()) } throws IOException("offline")

        val result = repository.getExportRows(YearMonth.of(2026, 9))

        assertTrue((result as Resource.Error).isOffline)
    }
}
