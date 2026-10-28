package com.android.coreapp.ui.screen.home

import com.android.core.common.Resource
import com.android.coreapp.HomeViewModelHarness
import com.android.coreapp.attendanceConfig
import com.android.coreapp.attendanceSlot
import com.android.coreapp.homeTest
import com.android.coreapp.pendingPunch
import com.android.coreapp.resetProcessWideState
import com.android.coreapp.savedAttendanceConfig
import com.android.coreapp.silenceAndroidLog
import com.android.coreapp.startHome
import com.android.feature.attendance.domain.model.AttendanceConfig
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Instant

/**
 * What Beranda's Presensi card draws while a tap has not reached the server (SG-345): the queued
 * tap's time fills the empty column, and offline the card opens from the copy Presensi saved.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeTodayAttendanceTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = HomeViewModelHarness()

    private val offline = { flowOf(Resource.Loading(), Resource.Error<AttendanceConfig>("offline", isOffline = true)) }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        resetProcessWideState()
        unmockkAll()
    }

    private fun iso(millis: Long) = Instant.ofEpochMilli(millis).toString()

    @Test
    fun `a queued Pulang shows its tap time, so the card reads Selesai`() = harness.homeTest {
        val checkedIn = "2026-08-27T00:05:00Z"
        val tappedAt = System.currentTimeMillis()
        harness.attendanceAnswer = {
            flowOf(Resource.Loading(), Resource.Success(attendanceConfig(slots = listOf(attendanceSlot().copy(checkInAt = checkedIn)))))
        }
        harness.queuedPunches = listOf(pendingPunch(isCheckIn = false, tappedAtMillis = tappedAt))

        val shown = startHome(harness).uiState.value.shownAttendance

        assertEquals(checkedIn, shown?.checkInAt)
        assertEquals(iso(tappedAt), shown?.checkOutAt)
    }

    @Test
    fun `a queued Masuk shows its tap time, so the card offers Pulang`() = harness.homeTest {
        val tappedAt = System.currentTimeMillis()
        harness.queuedPunches = listOf(pendingPunch(isCheckIn = true, tappedAtMillis = tappedAt))

        val shown = startHome(harness).uiState.value.shownAttendance

        assertEquals(iso(tappedAt), shown?.checkInAt)
        assertNull(shown?.checkOutAt)
    }

    @Test
    fun `a time the server recorded wins over a queued one`() = harness.homeTest {
        val recorded = "2026-08-27T00:05:00Z"
        harness.attendanceAnswer = {
            flowOf(Resource.Loading(), Resource.Success(attendanceConfig(slots = listOf(attendanceSlot().copy(checkInAt = recorded)))))
        }
        harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))

        assertEquals(recorded, startHome(harness).uiState.value.shownAttendance?.checkInAt)
    }

    @Test
    fun `offline from the start, the card opens from today's saved copy with the queued tap on it`() = harness.homeTest {
        val tappedAt = System.currentTimeMillis()
        harness.attendanceAnswer = offline
        harness.savedConfig = savedAttendanceConfig()
        harness.queuedPunches = listOf(pendingPunch(isCheckIn = true, tappedAtMillis = tappedAt))

        val state = startHome(harness).uiState.value

        assertEquals(attendanceSlot().slotId, state.todayAttendance?.slotId)
        assertEquals("Asia/Makassar", state.attendanceTimeZone)
        assertEquals(iso(tappedAt), state.shownAttendance?.checkInAt)
    }

    @Test
    fun `a saved copy from another day is not drawn`() = harness.homeTest {
        harness.attendanceAnswer = offline
        harness.savedConfig = savedAttendanceConfig(savedAtMillis = System.currentTimeMillis() - 2 * 24 * 60 * 60 * 1000L)

        assertNull(startHome(harness).uiState.value.todayAttendance)
    }

    @Test
    fun `a failure that is not a lost connection does not open the saved copy`() = harness.homeTest {
        harness.attendanceAnswer = { flowOf(Resource.Loading(), Resource.Error("Gagal memuat")) }
        harness.savedConfig = savedAttendanceConfig()

        assertNull(startHome(harness).uiState.value.todayAttendance)
    }

    @Test
    fun `offline after a successful read keeps the slot it read, not the saved copy`() = harness.homeTest {
        val vm = startHome(harness)
        harness.attendanceAnswer = offline
        harness.savedConfig = savedAttendanceConfig(attendanceConfig(slots = listOf(attendanceSlot(slotId = "slot-lama"))))

        vm.onEvent(HomeEvent.LoadAttendanceStatus)
        advanceUntilIdle()

        assertEquals(attendanceSlot().slotId, vm.uiState.value.todayAttendance?.slotId)
    }
}
