package com.android.feature.attendance.ui.history

import com.android.core.common.Resource
import com.android.feature.attendance.FakeAttendanceRepository
import com.android.feature.attendance.SCHOOL_TIME_ZONE
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceExportUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.YearMonth

/**
 * Riwayat presensi: one month per request, narrowed by status on the device.
 *
 * The month is read whole — `/me/history` answers a row per day and a page of up to 100 — so what
 * can go wrong is the range asked for, a page small enough to lose the end of a month, an older
 * month's answer landing on a newer one, and the filter disagreeing with the list.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceHistoryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAttendanceRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun TestScope.started(): AttendanceHistoryViewModel = AttendanceHistoryViewModel(
        getAttendanceRecordsUseCase = GetAttendanceRecordsUseCase(repository),
        getAttendanceConfigUseCase = GetAttendanceConfigUseCase(repository),
        getAttendanceExportUseCase = GetAttendanceExportUseCase(repository),
        exportWriter = { _, _, _ -> error("No download in this test") }
    ).also { advanceUntilIdle() }

    @Test
    fun `the screen opens on the current month, asked for whole`() = runTest {
        started()

        val month = YearMonth.now()
        val query = repository.historyQueries.single()
        assertEquals(month.atDay(1).toString(), query.from)
        assertEquals(month.atEndOfMonth().toString(), query.to)
        assertEquals(1, query.page)
    }

    /** A page of 10 — the server's default — would drop the 11th day of every month. */
    @Test
    fun `the page holds a whole month`() = runTest {
        started()

        assertTrue(repository.historyQueries.single().limit >= 31)
        assertTrue(repository.historyQueries.single().limit <= 100)
    }

    @Test
    fun `picking a month asks for exactly that month`() = runTest {
        val vm = started()

        vm.selectMonth(YearMonth.of(2025, 2))
        advanceUntilIdle()

        val query = repository.historyQueries.last()
        assertEquals("2025-02-01", query.from)
        assertEquals("2025-02-28", query.to)
        assertEquals(YearMonth.of(2025, 2), vm.uiState.value.month)
    }

    @Test
    fun `picking the month already on screen asks for nothing`() = runTest {
        val vm = started()

        vm.selectMonth(vm.uiState.value.month)
        advanceUntilIdle()

        assertEquals(1, repository.historyQueries.size)
    }

    @Test
    fun `the newest day comes first whatever order the server answers in`() = runTest {
        repository.historyAnswer = {
            Resource.Success(
                listOf(
                    attendanceRecord(id = "a", date = "2026-09-01"),
                    attendanceRecord(id = "c", date = "2026-09-21"),
                    attendanceRecord(id = "b", date = "2026-09-11")
                )
            )
        }

        val rows = started().uiState.value.rows

        assertEquals(listOf("2026-09-21", "2026-09-11", "2026-09-01"), rows.map { it.date })
    }

    @Test
    fun `a filter narrows the list without asking the server again`() = runTest {
        repository.historyAnswer = {
            Resource.Success(
                listOf(
                    attendanceRecord(id = "a", date = "2026-09-01", outcome = AttendanceOutcome.PRESENT),
                    attendanceRecord(id = "b", date = "2026-09-02", outcome = AttendanceOutcome.SICK)
                )
            )
        }
        val vm = started()

        vm.selectFilter(AttendanceOutcome.SICK)
        advanceUntilIdle()

        assertEquals(listOf("2026-09-02"), vm.uiState.value.rows.map { it.date })
        assertEquals(1, repository.historyQueries.size)

        vm.selectFilter(null)
        assertEquals(2, vm.uiState.value.rows.size)
    }

    @Test
    fun `an empty filter says which status and which month`() = runTest {
        val vm = started()
        vm.selectMonth(YearMonth.of(2026, 9))
        vm.selectFilter(AttendanceOutcome.SICK)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.rows.isEmpty())
        assertEquals("Tidak ada status “Sakit” pada bulan September 2026.", vm.uiState.value.emptyMessage)
    }

    /** The older month is still loading when a newer one is picked; it must not land on top. */
    @Test
    fun `a slow answer for the previous month never replaces the month picked after it`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.historyGates[1] = gate
        repository.historyAnswer = { query ->
            Resource.Success(listOf(attendanceRecord(id = query.from.orEmpty(), date = query.from.orEmpty())))
        }
        val vm = AttendanceHistoryViewModel(
            getAttendanceRecordsUseCase = GetAttendanceRecordsUseCase(repository),
            getAttendanceConfigUseCase = GetAttendanceConfigUseCase(repository),
            getAttendanceExportUseCase = GetAttendanceExportUseCase(repository),
            exportWriter = { _, _, _ -> error("No download in this test") }
        )
        advanceUntilIdle()

        repository.historyGates.clear()
        vm.selectMonth(YearMonth.of(2026, 1))
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("2026-01-01"), vm.uiState.value.records.map { it.date })
    }

    @Test
    fun `a failed month says why and takes the spinner down`() = runTest {
        repository.historyAnswer = { Resource.Error("Masalah koneksi internet") }

        val state = started().uiState.value

        assertEquals("Masalah koneksi internet", state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun `a refresh after a failure asks again and clears the reason`() = runTest {
        repository.historyAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = started()

        repository.historyAnswer = { Resource.Success(listOf(attendanceRecord())) }
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(1, vm.uiState.value.records.size)
    }

    /** Entering this screen by any route gets the school's zone, so a punch reads the same on both. */
    @Test
    fun `the school's timezone is fetched for this screen rather than passed into it`() = runTest {
        repository.configAnswer = { Resource.Success(attendanceConfig()) }

        assertEquals(SCHOOL_TIME_ZONE, started().uiState.value.timeZoneId)
    }

    @Test
    fun `a timezone that fails to load leaves the formatter on the device's own`() = runTest {
        repository.configAnswer = { Resource.Error("Masalah koneksi internet") }

        val state = started().uiState.value

        assertNull(state.timeZoneId)
        assertNull(state.error)
    }
}
