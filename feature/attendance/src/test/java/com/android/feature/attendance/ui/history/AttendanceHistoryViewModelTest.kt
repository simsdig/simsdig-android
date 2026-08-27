package com.android.feature.attendance.ui.history

import com.android.core.common.Resource
import com.android.feature.attendance.FakeAttendanceRepository
import com.android.feature.attendance.SCHOOL_TIME_ZONE
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceRecap
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecapUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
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
import java.util.Calendar

/**
 * The history list: the month it asks for, and how it pages through it.
 *
 * The picker's selection is 1-based (`Calendar.MONTH + 1`), and `YearMonth` is too — so the range is
 * only right as long as both stay that way. Paging hangs off one number, `PAGE_SIZE`, and the two
 * things that can go wrong with it are a full page being read as the end of the list and a failed
 * page being skipped rather than retried.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceHistoryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAttendanceRepository()

    /** What the ViewModel asks for one page of. Anything shorter than this is the last page. */
    private val pageSize = 10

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
        getAttendanceRecapUseCase = GetAttendanceRecapUseCase(repository),
        getAttendanceConfigUseCase = GetAttendanceConfigUseCase(repository)
    ).also { advanceUntilIdle() }

    private fun fullPage(page: Int) = List(pageSize) { attendanceRecord(id = "p$page-$it") }

    // ---- the range the picker turns into ----

    /**
     * `AttendanceHistoryUiState` opens on `Calendar.MONTH + 1`, and `YearMonth` counts the same way.
     * One of the two drifting by one would ask the server for the wrong month with nothing on screen
     * to show for it.
     */
    @Test
    fun `the screen opens on the current month, counted the same way at both ends`() = runTest {
        val vm = started()

        val state = vm.uiState.value
        assertEquals(Calendar.getInstance().get(Calendar.MONTH) + 1, state.selectedMonth)
        assertEquals(
            String.format("%04d-%02d-01", state.selectedYear, state.selectedMonth),
            repository.historyQueries.first().from
        )
    }

    @Test
    fun `the month chosen in the picker becomes the whole of that month`() = runTest {
        val vm = started()

        vm.onMonthYearChanged(month = 2, year = 2024)
        advanceUntilIdle()

        val query = repository.historyQueries.last()
        assertEquals("2024-02-01", query.from)
        assertEquals("2024-02-29", query.to)
        assertEquals(pageSize, query.limit)
    }

    /** February's end moves with the year, which is the whole reason the range is derived and not built. */
    @Test
    fun `a February that is not a leap year ends two days earlier`() = runTest {
        val vm = started()

        vm.onMonthYearChanged(month = 2, year = 2026)
        advanceUntilIdle()

        assertEquals("2026-02-28", repository.historyQueries.last().to)
    }

    @Test
    fun `the summary covers exactly the range the list is paged from`() = runTest {
        val vm = started()

        vm.onMonthYearChanged(month = 7, year = 2026)
        advanceUntilIdle()

        assertEquals("2026-07-01" to "2026-07-31", repository.recapRanges.last())
        assertEquals("Juli 2026", vm.uiState.value.recapPeriodLabel)
    }

    // ---- paging ----

    /** A page that came back short is the last one; anything else keeps the door open for more. */
    @Test
    fun `a page shorter than the page size ends the list`() = runTest {
        repository.historyAnswer = { Resource.Success(listOf(attendanceRecord())) }

        assertTrue(started().uiState.value.isEndReached)
    }

    @Test
    fun `a full page is never the end`() = runTest {
        repository.historyAnswer = { Resource.Success(fullPage(1)) }

        val vm = started()

        assertFalse(vm.uiState.value.isEndReached)
        assertEquals(pageSize, vm.uiState.value.attendanceRecords.size)
    }

    @Test
    fun `page two is appended to page one rather than swapped for it`() = runTest {
        repository.historyAnswer = { query ->
            Resource.Success(if (query.page == 1) fullPage(1) else listOf(attendanceRecord(id = "p2-0")))
        }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(pageSize + 1, vm.uiState.value.attendanceRecords.size)
        assertEquals("p2-0", vm.uiState.value.attendanceRecords.last().id)
        assertEquals(2, vm.uiState.value.currentPage)
        assertTrue(vm.uiState.value.isEndReached)
    }

    /**
     * The page number only advances on success. Advancing it on failure would skip the page that
     * failed — the reader retries and gets page 3, with page 2 gone for good.
     */
    @Test
    fun `a page that failed is retried at the same page number`() = runTest {
        var failPageTwo = true
        repository.historyAnswer = { query ->
            when {
                query.page == 1 -> Resource.Success(fullPage(1))
                failPageTwo -> Resource.Error("Masalah koneksi internet")
                else -> Resource.Success(listOf(attendanceRecord(id = "p2-0")))
            }
        }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.currentPage)
        assertEquals("Masalah koneksi internet", vm.uiState.value.historyError)

        failPageTwo = false
        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 2, 2), repository.historyQueries.map { it.page })
        assertEquals(2, vm.uiState.value.currentPage)
        assertNull(vm.uiState.value.historyError)
    }

    @Test
    fun `loadMore does nothing once the list has ended`() = runTest {
        repository.historyAnswer = { Resource.Success(listOf(attendanceRecord())) }
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1), repository.historyQueries.map { it.page })
    }

    @Test
    fun `loadMore does nothing while a page is already in flight`() = runTest {
        repository.historyAnswer = { Resource.Success(fullPage(1)) }
        val inFlight = CompletableDeferred<Unit>()
        repository.historyGates[2] = inFlight
        val vm = started()

        vm.loadMore()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isLoadingMore)

        vm.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(1, 2), repository.historyQueries.map { it.page })

        inFlight.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoadingMore)
    }

    // ---- changing the month, and starting over ----

    /** Dropped on the spot rather than left showing last month's totals above this month's list. */
    @Test
    fun `changing the month drops the summary that belonged to the old one`() = runTest {
        repository.recapAnswer = { from, to -> Resource.Success(attendanceRecap(from = from, to = to)) }
        repository.historyAnswer = { Resource.Success(fullPage(1)) }
        val vm = started()
        vm.onMonthYearChanged(month = 7, year = 2026)
        advanceUntilIdle()
        assertEquals("2026-07-01", vm.uiState.value.recap?.from)
        assertEquals(pageSize, vm.uiState.value.attendanceRecords.size)

        vm.onMonthYearChanged(month = 8, year = 2026)

        assertNull(vm.uiState.value.recap)
        assertTrue(vm.uiState.value.attendanceRecords.isEmpty())
        assertEquals(1, vm.uiState.value.currentPage)
        assertFalse(vm.uiState.value.isEndReached)

        advanceUntilIdle()
        assertEquals("2026-08-01", vm.uiState.value.recap?.from)
    }

    @Test
    fun `a refresh replaces the list rather than appending to it`() = runTest {
        repository.historyAnswer = { Resource.Success(fullPage(1)) }
        val vm = started()
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(pageSize * 2, vm.uiState.value.attendanceRecords.size)

        vm.refresh()
        advanceUntilIdle()

        assertEquals(pageSize, vm.uiState.value.attendanceRecords.size)
        assertEquals(1, vm.uiState.value.currentPage)
        assertFalse(vm.uiState.value.isEndReached)
    }

    // ---- what stays quiet ----

    /**
     * The list is the page's job. A missing summary or a missing timezone must not produce a second
     * error for the same screen, and must not be mistaken for the list having failed.
     */
    @Test
    fun `a summary that fails to load says nothing at all`() = runTest {
        repository.recapAnswer = { _, _ -> Resource.Error("Rekap tidak tersedia") }
        repository.historyAnswer = { Resource.Success(listOf(attendanceRecord())) }

        val state = started().uiState.value

        assertNull(state.recap)
        assertNull(state.historyError)
        assertEquals(1, state.attendanceRecords.size)
    }

    @Test
    fun `a timezone that fails to load leaves the formatter on the device's own`() = runTest {
        repository.configAnswer = { Resource.Error("Masalah koneksi internet") }

        val state = started().uiState.value

        assertNull(state.timeZoneId)
        assertNull(state.historyError)
    }

    /** Entering this screen by any route gets the school's zone, so a punch reads the same on both. */
    @Test
    fun `the school's timezone is fetched for this screen rather than passed into it`() = runTest {
        repository.configAnswer = { Resource.Success(attendanceConfig()) }

        assertEquals(SCHOOL_TIME_ZONE, started().uiState.value.timeZoneId)
    }

    @Test
    fun `a first page that fails leaves its reason on screen and the spinner down`() = runTest {
        repository.historyAnswer = { Resource.Error("Masalah koneksi internet") }

        val state = started().uiState.value

        assertEquals("Masalah koneksi internet", state.historyError)
        assertFalse(state.isLoading)
        assertFalse(state.isLoadingMore)
    }
}
