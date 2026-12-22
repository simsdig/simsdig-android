package com.android.feature.attendance.data.repository

import com.android.core.common.Resource
import com.android.core.common.time.SchoolTimeZone
import com.android.feature.attendance.InMemoryPreferences
import com.android.feature.attendance.SERVER_TIME
import com.android.feature.attendance.attendanceRepository
import com.android.feature.attendance.data.local.AttendanceOfflineCache
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceWeekDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekResponse
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.coEvery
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
import java.time.LocalDate
import java.time.ZoneId

/**
 * The school's zone reaches other features only through what Presensi receives (SG-722): every
 * config and week that arrives, or is opened from the offline copy, reports it to [SchoolTimeZone].
 */
class AttendanceRepositorySchoolZoneTest {

    private val apiService = mockk<AttendanceApiService>()
    private val cache = AttendanceOfflineCache(InMemoryPreferences()) { "guru-1" }
    private val schoolTimeZone = SchoolTimeZone(school = { "https://sman1.example.sch.id/" })
    private val repository = attendanceRepository(apiService, cache, schoolTimeZone = schoolTimeZone)

    private val from = LocalDate.of(2026, 10, 5)
    private val to = LocalDate.of(2026, 10, 11)

    @Before
    fun setUp() = silenceAndroidLog()

    @After
    fun tearDown() = unmockkAll()

    private fun configBody(timeZone: String?) = AttendanceConfigResponse(
        success = true,
        result = AttendanceConfigDto(serverTime = SERVER_TIME, timeZone = timeZone)
    )

    private fun weekBody(timeZone: String?) = AttendanceWeekResponse(
        success = true,
        result = AttendanceWeekDto(timeZone = timeZone)
    )

    @Test
    fun `the config's zone becomes the school's`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody("Asia/Jakarta"))

        repository.getConfig()

        assertEquals(ZoneId.of("Asia/Jakarta"), schoolTimeZone.zone())
    }

    @Test
    fun `the week's zone becomes the school's`() = runTest {
        coEvery { apiService.getWeek(any(), any()) } returns Response.success(weekBody("Asia/Jayapura"))

        repository.getWeek(from, to)

        assertEquals(ZoneId.of("Asia/Jayapura"), schoolTimeZone.zone())
    }

    /** The mapper fills a missing zone with Jakarta for Presensi's own use; that guess must not become the school's. */
    @Test
    fun `a config without a zone leaves the fallback alone`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody(null))

        repository.getConfig()

        assertEquals(SchoolTimeZone.FALLBACK, schoolTimeZone.zone())
    }

    @Test
    fun `the saved config reports its zone when opened offline in a new session`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody("Asia/Jakarta"))
        repository.getConfig()
        val freshZone = SchoolTimeZone(school = { "https://sman1.example.sch.id/" })
        val nextLaunch = attendanceRepository(apiService, cache, schoolTimeZone = freshZone)

        nextLaunch.getSavedConfig()

        assertEquals(ZoneId.of("Asia/Jakarta"), freshZone.zone())
    }

    /** Only offline opens the saved config for Presensi; a server error must still not lose the zone at the next launch. */
    @Test
    fun `a config the server fails on reports the saved copy's zone`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody("Asia/Jakarta"))
        repository.getConfig()
        val freshZone = SchoolTimeZone(school = { "https://sman1.example.sch.id/" })
        val nextLaunch = attendanceRepository(apiService, cache, schoolTimeZone = freshZone)
        coEvery { apiService.getConfig() } returns Response.error(500, "{}".toResponseBody("application/json".toMediaTypeOrNull()))

        val result = nextLaunch.getConfig()

        assertTrue(result is Resource.Error)
        assertEquals(ZoneId.of("Asia/Jakarta"), freshZone.zone())
    }

    @Test
    fun `a config that cannot be reached reports the saved copy's zone`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody("Asia/Jakarta"))
        repository.getConfig()
        val freshZone = SchoolTimeZone(school = { "https://sman1.example.sch.id/" })
        val nextLaunch = attendanceRepository(apiService, cache, schoolTimeZone = freshZone)
        coEvery { apiService.getConfig() } throws IOException("unreachable")

        nextLaunch.getConfig()

        assertEquals(ZoneId.of("Asia/Jakarta"), freshZone.zone())
    }

    @Test
    fun `the saved week reports its zone when the week cannot be read`() = runTest {
        coEvery { apiService.getWeek(any(), any()) } returns Response.success(weekBody("Asia/Jayapura"))
        repository.getWeek(from, to)
        val freshZone = SchoolTimeZone(school = { "https://sman1.example.sch.id/" })
        val nextLaunch = attendanceRepository(apiService, cache, schoolTimeZone = freshZone)
        coEvery { apiService.getWeek(any(), any()) } throws IOException("unreachable")

        nextLaunch.getWeek(from, to)

        assertEquals(ZoneId.of("Asia/Jayapura"), freshZone.zone())
    }

    @Test
    fun `a refused config says nothing about the zone`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(
            AttendanceConfigResponse(success = false, message = "Ditolak", result = AttendanceConfigDto(timeZone = "Asia/Jakarta"))
        )

        repository.getConfig()

        assertEquals(SchoolTimeZone.FALLBACK, schoolTimeZone.zone())
    }
}
