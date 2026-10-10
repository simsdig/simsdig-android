package com.android.feature.attendance.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.android.core.common.Resource
import com.android.feature.attendance.InMemoryPreferences
import com.android.feature.attendance.SERVER_TIME
import com.android.feature.attendance.attendanceRepository
import com.android.feature.attendance.data.local.AttendanceOfflineCache
import com.android.feature.attendance.data.remote.AttendanceApiService
import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceRecordDto
import com.android.feature.attendance.data.remote.dto.AttendanceRecordListResponse
import com.android.feature.attendance.data.remote.dto.AttendanceHolidayDto
import com.android.feature.attendance.data.remote.dto.AttendanceScheduleDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekDayDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekGroupDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekResponse
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.usecase.ClockReading
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.coEvery
import io.mockk.unmockkAll
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * The copies Presensi and Riwayat Presensi open from offline (SG-199, KB SG-A-12 rules 101 to 104):
 * what is saved, when it is replaced, who can read it back, and which failures may be answered
 * from it.
 */
class AttendanceRepositoryOfflineCopyTest {

    private val apiService = mockk<AttendanceApiService>()
    private val preferences = InMemoryPreferences()
    private var userId: String? = "guru-1"
    private val cache = AttendanceOfflineCache(preferences) { userId }
    private val arrival = ClockReading(wallMillis = 1_000L, elapsedMillis = 500L, bootCount = 4)
    private val repository = attendanceRepository(apiService, cache) { arrival }

    private val october: YearMonth = YearMonth.of(2026, 10)

    @Before
    fun setUp() = silenceAndroidLog()

    @After
    fun tearDown() = unmockkAll()

    private fun configBody(slotState: String = "CHECK_IN") = AttendanceConfigResponse(
        success = true,
        result = AttendanceConfigDto(
            serverTime = SERVER_TIME,
            timeZone = "Asia/Makassar",
            slots = listOf(AttendanceSlotDto(slotId = "slot-1", code = "DAILY", kind = "DAILY", state = slotState))
        )
    )

    private fun monthBody(vararg days: Pair<String, String>) = AttendanceRecordListResponse(
        success = true,
        result = days.map { (date, outcome) -> AttendanceRecordDto(id = "r-$date", date = date, outcome = outcome) }
    )

    private fun errorBody() = """{"message":"Internal Server Error"}""".toResponseBody("application/json".toMediaTypeOrNull())

    // ---- the config ----

    @Test
    fun `a config that decoded is saved with the clocks it arrived on`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody())

        repository.getConfig()

        val saved = repository.getSavedConfig()
        assertEquals(SERVER_TIME, saved?.config?.serverTime)
        assertEquals(SlotState.CHECK_IN, saved?.config?.slots?.single()?.state)
        assertEquals(arrival, saved?.receivedAt)
    }

    @Test
    fun `every successful read replaces the saved config`() = runTest {
        coEvery { apiService.getConfig() } returnsMany listOf(
            Response.success(configBody(slotState = "CHECK_IN")),
            Response.success(configBody(slotState = "CHECK_OUT"))
        )

        repository.getConfig()
        repository.getConfig()

        assertEquals(SlotState.CHECK_OUT, repository.getSavedConfig()?.config?.slots?.single()?.state)
    }

    @Test
    fun `a refused config read keeps the last saved answer and is not offline`() = runTest {
        coEvery { apiService.getConfig() } returnsMany listOf(
            Response.success(configBody()),
            Response.error(500, errorBody())
        )

        repository.getConfig()
        val refused = repository.getConfig()

        assertFalse((refused as Resource.Error).isOffline)
        assertEquals(SERVER_TIME, repository.getSavedConfig()?.config?.serverTime)
    }

    @Test
    fun `a config read that never reached the server is offline`() = runTest {
        coEvery { apiService.getConfig() } throws IOException("unreachable")
        assertTrue((repository.getConfig() as Resource.Error).isOffline)

        coEvery { apiService.getConfig() } throws SocketTimeoutException("timeout")
        assertTrue((repository.getConfig() as Resource.Error).isOffline)
    }

    @Test
    fun `another account never reads the saved config`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody())
        repository.getConfig()

        userId = "siswa-1"

        assertNull(repository.getSavedConfig())
    }

    @Test
    fun `sign-out deletes the saved config and every saved month`() = runTest {
        coEvery { apiService.getConfig() } returns Response.success(configBody())
        coEvery { apiService.getHistory(any(), any(), any(), any()) } returns
            Response.success(monthBody("2026-10-01" to "PRESENT"))
        repository.getConfig()
        repository.getMonthHistory(october)

        cache.onSignedOut()

        assertNull(repository.getSavedConfig())
        coEvery { apiService.getHistory(any(), any(), any(), any()) } throws IOException("unreachable")
        assertTrue(repository.getMonthHistory(october) is Resource.Error)
    }

    /** The answer arrived; the screen must not fail because the phone could not keep a copy of it. */
    @Test
    fun `a copy that cannot be saved is logged, and the answer still lands`() = runTest {
        val broken = attendanceRepository(apiService, AttendanceOfflineCache(UnwritablePreferences()) { userId })
        coEvery { apiService.getConfig() } returns Response.success(configBody())
        coEvery { apiService.getHistory(any(), any(), any(), any()) } returns
            Response.success(monthBody("2026-10-01" to "PRESENT"))

        assertTrue(broken.getConfig() is Resource.Success)
        assertTrue(broken.getMonthHistory(october) is Resource.Success)
    }

    // ---- the history ----

    @Test
    fun `a month is read whole`() = runTest {
        coEvery { apiService.getHistory(1, 100, "2026-10-01", "2026-10-31") } returns
            Response.success(monthBody("2026-10-01" to "PRESENT"))

        assertTrue(repository.getMonthHistory(october) is Resource.Success)
    }

    @Test
    fun `offline, a month read before is served from its copy with its statuses`() = runTest {
        coEvery { apiService.getHistory(any(), any(), any(), any()) } returns Response.success(
            monthBody("2026-10-01" to "PRESENT", "2026-10-02" to "SICK")
        )
        repository.getMonthHistory(october)

        coEvery { apiService.getHistory(any(), any(), any(), any()) } throws IOException("unreachable")
        val offline = repository.getMonthHistory(october)

        assertTrue(offline is Resource.Success)
        assertEquals(listOf("2026-10-01", "2026-10-02"), offline.data?.map { it.date })
        assertEquals(listOf(AttendanceOutcome.PRESENT, AttendanceOutcome.SICK), offline.data?.map { it.outcome })
    }

    @Test
    fun `offline, a month never read fails as usual`() = runTest {
        coEvery { apiService.getHistory(any(), any(), "2026-10-01", any()) } returns
            Response.success(monthBody("2026-10-01" to "PRESENT"))
        repository.getMonthHistory(october)

        coEvery { apiService.getHistory(any(), any(), any(), any()) } throws SocketTimeoutException("timeout")
        val unread = repository.getMonthHistory(YearMonth.of(2026, 9))

        assertTrue(unread is Resource.Error)
        assertEquals(ErrorMessages.TIMEOUT_ERROR, unread.message)
    }

    @Test
    fun `every successful read replaces the month's copy`() = runTest {
        coEvery { apiService.getHistory(any(), any(), any(), any()) } returnsMany listOf(
            Response.success(monthBody("2026-10-01" to "PRESENT")),
            Response.success(monthBody("2026-10-01" to "SICK", "2026-10-02" to "PRESENT"))
        )
        repository.getMonthHistory(october)
        repository.getMonthHistory(october)

        coEvery { apiService.getHistory(any(), any(), any(), any()) } throws IOException("unreachable")
        val offline = repository.getMonthHistory(october)

        assertEquals(listOf(AttendanceOutcome.SICK, AttendanceOutcome.PRESENT), offline.data?.map { it.outcome })
    }

    /** A refusal is the server's own word about the month, not something a copy may paper over. */
    @Test
    fun `a refused month read is not answered from the copy`() = runTest {
        coEvery { apiService.getHistory(any(), any(), any(), any()) } returns
            Response.success(monthBody("2026-10-01" to "PRESENT"))
        repository.getMonthHistory(october)

        coEvery { apiService.getHistory(any(), any(), any(), any()) } returns Response.error(500, errorBody())

        assertTrue(repository.getMonthHistory(october) is Resource.Error)
    }

    @Test
    fun `another account never reads a saved month`() = runTest {
        coEvery { apiService.getHistory(any(), any(), any(), any()) } returns
            Response.success(monthBody("2026-10-01" to "PRESENT"))
        repository.getMonthHistory(october)

        userId = "siswa-1"
        coEvery { apiService.getHistory(any(), any(), any(), any()) } throws IOException("unreachable")

        assertTrue(repository.getMonthHistory(october) is Resource.Error)
    }

    // ---- the week and the holidays (SG-200) ----

    private val from = LocalDate.of(2026, 10, 5)
    private val to = LocalDate.of(2027, 10, 5)

    private fun weekBody(checkInOpenAt: String = "06:00", holiday: String = "Hari Guru") = AttendanceWeekResponse(
        success = true,
        result = AttendanceWeekDto(
            timeZone = "Asia/Makassar",
            group = AttendanceWeekGroupDto(id = "slot-1", name = "Guru"),
            week = (1..7).map { day ->
                AttendanceWeekDayDto(
                    dayOfWeek = day,
                    schedules = if (day <= 5) {
                        listOf(
                            AttendanceScheduleDto(
                                scheduleId = "s-$day",
                                checkInOpenAt = checkInOpenAt,
                                startAt = "07:00",
                                checkInCloseAt = "10:00",
                                checkOutOpenAt = "14:00",
                                endAt = "15:00",
                                checkOutCloseAt = "18:00",
                                requiresCheckOut = true
                            )
                        )
                    } else {
                        emptyList()
                    }
                )
            },
            holidays = listOf(AttendanceHolidayDto(date = "2026-11-25", type = "SCHOOL_HOLIDAY", title = holiday))
        )
    )

    @Test
    fun `the week is read for the range asked, and saved`() = runTest {
        coEvery { apiService.getWeek("2026-10-05", "2027-10-05") } returns Response.success(weekBody())

        val read = repository.getWeek(from, to)

        assertTrue(read is Resource.Success)
        val saved = repository.getSavedWeek()
        assertEquals("06:00", saved?.schedulesOn(DayOfWeek.MONDAY)?.single()?.window?.checkInOpenAt)
        assertEquals("Hari Guru", saved?.holidayOn(LocalDate.of(2026, 11, 25))?.title)
    }

    @Test
    fun `every successful read replaces the saved week`() = runTest {
        coEvery { apiService.getWeek(any(), any()) } returnsMany listOf(
            Response.success(weekBody(checkInOpenAt = "06:00", holiday = "Hari Guru")),
            Response.success(weekBody(checkInOpenAt = "06:30", holiday = "Libur Semester"))
        )

        repository.getWeek(from, to)
        repository.getWeek(from, to)

        val saved = repository.getSavedWeek()
        assertEquals("06:30", saved?.schedulesOn(DayOfWeek.FRIDAY)?.single()?.window?.checkInOpenAt)
        assertEquals("Libur Semester", saved?.holidayOn(LocalDate.of(2026, 11, 25))?.title)
    }

    /** What was shown online for a weekday is what comes back offline for it. */
    @Test
    fun `offline, the week read before is answered from its copy, windows and holidays alike`() = runTest {
        coEvery { apiService.getWeek(any(), any()) } returns Response.success(weekBody())
        val online = repository.getWeek(from, to).data

        coEvery { apiService.getWeek(any(), any()) } throws IOException("unreachable")
        val offline = repository.getWeek(from, to)

        assertTrue(offline is Resource.Success)
        assertEquals(online, offline.data)
    }

    @Test
    fun `offline with no week saved fails as usual`() = runTest {
        coEvery { apiService.getWeek(any(), any()) } throws SocketTimeoutException("timeout")

        val read = repository.getWeek(from, to)

        assertTrue((read as Resource.Error).isOffline)
        assertEquals(ErrorMessages.TIMEOUT_ERROR, read.message)
    }

    @Test
    fun `a refused week read is not answered from the copy, and the copy stays`() = runTest {
        coEvery { apiService.getWeek(any(), any()) } returnsMany listOf(
            Response.success(weekBody()),
            Response.error(422, errorBody())
        )
        repository.getWeek(from, to)

        val refused = repository.getWeek(from, to)

        assertFalse((refused as Resource.Error).isOffline)
        assertEquals("06:00", repository.getSavedWeek()?.schedulesOn(DayOfWeek.MONDAY)?.single()?.window?.checkInOpenAt)
    }

    @Test
    fun `another account never reads the saved week`() = runTest {
        coEvery { apiService.getWeek(any(), any()) } returns Response.success(weekBody())
        repository.getWeek(from, to)

        userId = "siswa-1"

        assertNull(repository.getSavedWeek())
        coEvery { apiService.getWeek(any(), any()) } throws IOException("unreachable")
        assertTrue(repository.getWeek(from, to) is Resource.Error)
    }

    @Test
    fun `sign-out deletes the saved week and its holidays`() = runTest {
        coEvery { apiService.getWeek(any(), any()) } returns Response.success(weekBody())
        repository.getWeek(from, to)

        cache.onSignedOut()

        assertNull(repository.getSavedWeek())
        coEvery { apiService.getWeek(any(), any()) } throws IOException("unreachable")
        assertTrue(repository.getWeek(from, to) is Resource.Error)
    }

    /** A disk that refuses every write — what a full or corrupted preferences file looks like. */
    private class UnwritablePreferences : DataStore<Preferences> {
        private val delegate = InMemoryPreferences()
        override val data: Flow<Preferences> = delegate.data
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            throw IOException("No space left on device")
    }
}
