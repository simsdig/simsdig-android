package com.android.feature.attendance.ui

import com.android.core.common.Resource
import com.android.feature.attendance.AttendanceViewModelHarness
import com.android.feature.attendance.SERVER_TIME
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceHoliday
import com.android.feature.attendance.attendanceSchedule
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.attendanceTest
import com.android.feature.attendance.attendanceWeek
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.usecase.ClockReading
import com.android.feature.attendance.pendingPunch
import com.android.feature.attendance.settle
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.slotWindow
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/**
 * The weekly schedule and the holidays on Presensi (SG-200, KB SG-A-12 rules 99 to 103): read on
 * every open and refresh, and offline on a later day, the day is drawn from the saved week.
 *
 * The harness's phone reads [SERVER_TIME] — Friday 31 July 2026, 09:00 WITA.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelWeekTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = AttendanceViewModelHarness()
    private val serverMillis = Instant.parse(SERVER_TIME).toEpochMilli()

    private val offline = Resource.Error<AttendanceConfig>("Masalah koneksi internet", isOffline = true)

    private val friday = attendanceSchedule(
        scheduleId = "jumat",
        window = slotWindow(
            checkInOpenAt = "06:00", startAt = "07:00", checkInCloseAt = "10:00",
            checkOutOpenAt = "11:00", endAt = "11:30", checkOutCloseAt = "13:00"
        )
    )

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

    /**
     * A config saved [daysAgo] days before [SERVER_TIME]. It arrived as long before the machine's own
     * clock, so the offset it carries puts the screen's "now" — the machine's clock plus that offset —
     * at [SERVER_TIME], wherever and whenever the test runs.
     */
    private fun savedDaysAgo(daysAgo: Long = 3): SavedAttendanceConfig {
        val gap = daysAgo * 24 * 60 * 60_000L
        return SavedAttendanceConfig(
            config = attendanceConfig(
                serverTime = Instant.ofEpochMilli(serverMillis - gap).toString(),
                slots = listOf(attendanceSlot(slotId = "slot-1", state = SlotState.DONE, checkInAt = "2026-07-28T00:05:00Z"))
            ),
            receivedAt = ClockReading(wallMillis = System.currentTimeMillis() - gap, elapsedMillis = 1_000L, bootCount = 6)
        )
    }

    private fun TestScope.opened(): AttendanceViewModel {
        val vm = harness.build()
        settle()
        vm.onLocationPermissionGranted()
        settle()
        return vm
    }

    private fun AttendanceViewModel.body() = AttendancePresenter.present(uiState.value).body

    @Test
    fun `on open the week is read from the school's today for a year, and listed`() = harness.attendanceTest {
        val week = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(friday)))
        harness.repository.weekAnswer = { _, _ -> Resource.Success(week) }

        val vm = opened()

        assertEquals(listOf(LocalDate.of(2026, 7, 31) to LocalDate.of(2027, 7, 31)), harness.repository.weekRanges)
        assertEquals(week, vm.uiState.value.week)
    }

    @Test
    fun `a refresh reads the week again`() = harness.attendanceTest {
        harness.repository.weekAnswer = { _, _ -> Resource.Success(attendanceWeek()) }
        val vm = opened()

        vm.refresh()
        settle()

        assertEquals(2, harness.repository.weekRanges.size)
    }

    @Test
    fun `offline on a later day, Presensi draws the day's windows from the saved week`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = savedDaysAgo()
        harness.repository.savedWeek = attendanceWeek(days = mapOf(DayOfWeek.FRIDAY to listOf(friday)))

        val vm = opened()

        val state = vm.uiState.value
        assertNull(state.configError)
        assertEquals("slot-1", state.activeSlot?.slotId)
        assertEquals(friday.window, state.activeSlot?.window)
        assertEquals(SlotState.CHECK_IN, state.activeSlot?.state)
        // Nothing of the day the config was saved on carries over.
        assertNull(state.activeSlot?.checkInAt)
        assertTrue(vm.body() is AttendanceBody.Punch)
    }

    @Test
    fun `offline on a holiday date seen before, Presensi says Libur and names it`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = savedDaysAgo()
        harness.repository.savedWeek = attendanceWeek(
            days = mapOf(DayOfWeek.FRIDAY to listOf(friday)),
            holidays = listOf(attendanceHoliday(date = "2026-07-31", kind = HolidayKind.SCHOOL_HOLIDAY, title = "Libur Semester"))
        )

        val vm = opened()

        assertEquals(AttendanceBody.DayOff(title = "Libur", subtitle = "Libur Semester"), vm.body())
    }

    @Test
    fun `offline on a weekday with no schedule, Presensi says there is none`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = savedDaysAgo()
        harness.repository.savedWeek = attendanceWeek(days = mapOf(DayOfWeek.MONDAY to listOf(friday)))

        val vm = opened()

        val body = vm.body()
        assertTrue(body is AttendanceBody.DayOff)
        assertEquals("Tidak ada presensi", (body as AttendanceBody.DayOff).title)
    }

    @Test
    fun `offline, today's queued check-in moves the saved day on to the check-out`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = savedDaysAgo()
        harness.repository.savedWeek = attendanceWeek(days = mapOf(DayOfWeek.FRIDAY to listOf(friday)))
        // Tapped at 07:30 WITA today.
        val tapMillis = serverMillis - 90 * 60_000L
        harness.offlineQueueStore.add(pendingPunch(tap = ClockReading(tapMillis, 0L, 6), queuedAtEpochMillis = tapMillis))

        val vm = opened()

        // Between the check-in window and the check-out one: the departure is next, not open yet.
        assertEquals(SlotState.NOT_OPEN, vm.uiState.value.activeSlot?.state)
        val action = (vm.body() as AttendanceBody.Punch).action
        assertEquals("Pulang", action.label)
        assertEquals("Presensi pulang dibuka pukul 11.00.", action.helper)
    }

    @Test
    fun `offline with no week saved, a config from another day still shows the failure`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = savedDaysAgo()
        harness.repository.savedWeek = null

        val vm = opened()

        assertEquals("Masalah koneksi internet", vm.uiState.value.configError)
        assertNull(vm.uiState.value.config)
    }
}
