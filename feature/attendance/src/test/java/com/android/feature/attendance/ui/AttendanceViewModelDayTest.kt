package com.android.feature.attendance.ui

import com.android.core.common.Resource
import com.android.feature.attendance.AttendanceViewModelHarness
import com.android.feature.attendance.TODAY
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.attendanceTest
import com.android.feature.attendance.data.local.AttendancePendingPunch
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.record
import com.android.feature.attendance.settle
import com.android.feature.attendance.settleUntil
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/**
 * What SG-127's screens read off the day beyond the punches themselves: a punch still in the offline
 * queue, a declared status and its withdrawal, and whether location may be asked for.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelDayTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = AttendanceViewModelHarness()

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

    private fun TestScope.started(): AttendanceViewModel = harness.build().also {
        settle()
        it.onLocationPermissionGranted()
        settle()
    }

    private fun queued(isCheckIn: Boolean, at: String) = AttendancePendingPunch(
        clientRequestId = "queued-$at",
        slotId = "slot-1",
        isCheckIn = isCheckIn,
        latitude = null,
        longitude = null,
        accuracyMeters = null,
        note = "Macet",
        localPhotoFilePath = "/photos/queued.jpg",
        queuedAtEpochMillis = Instant.parse(at).toEpochMilli(),
        tapWallMillis = Instant.parse(at).toEpochMilli()
    )

    // ---- the offline queue ----

    @Test
    fun `today's queued arrival is on screen at the time it was tapped, in the school's zone`() = harness.attendanceTest {
        harness.offlineQueueStore.add(queued(isCheckIn = true, at = "2026-07-30T23:14:00Z"))

        val vm = started()
        settleUntil { vm.uiState.value.queuedCheckIn != null }

        val queuedIn = vm.uiState.value.queuedCheckIn!!
        assertEquals("07.14", queuedIn.time)
        assertEquals("Macet", queuedIn.note)
        assertEquals("/photos/queued.jpg", queuedIn.photoPath)
        assertNull(vm.uiState.value.queuedCheckOut)
    }

    @Test
    fun `a punch queued on another day is not today's`() = harness.attendanceTest {
        harness.offlineQueueStore.add(queued(isCheckIn = true, at = "2026-07-29T23:14:00Z"))

        val vm = started()
        settleUntil { vm.uiState.value.todayRecord != null || harness.repository.historyQueries.isNotEmpty() }
        settle()

        assertNull(vm.uiState.value.queuedCheckIn)
    }

    // ---- a declared day ----

    @Test
    fun `a status the reader filed shows its whole run and may be withdrawn`() = harness.attendanceTest {
        harness.repository.historyAnswer = { query ->
            val own = listOf("2026-07-31", "2026-08-01", "2026-08-02").map { date ->
                attendanceRecord(
                    id = date,
                    date = date,
                    outcome = AttendanceOutcome.SICK,
                    checkInAt = null,
                    statusSource = StatusSource.SELF
                )
            }
            Resource.Success(if (query.from == query.to) own.take(1) else own)
        }

        val vm = started()
        settleUntil { vm.uiState.value.leave != null }

        val leave = vm.uiState.value.leave!!
        assertEquals("Sakit", leave.status)
        assertEquals("31 Juli 2026 – 2 Agustus 2026", leave.dateRange)
        assertTrue(leave.canCancel)
        assertNull(leave.letterNumber)
    }

    @Test
    fun `withdrawing a filing cancels every day of its run, from today`() = harness.attendanceTest {
        harness.repository.historyAnswer = { query ->
            val own = listOf(TODAY, "2026-08-01").map { date ->
                attendanceRecord(id = date, date = date, outcome = AttendanceOutcome.EXCUSED, checkInAt = null, statusSource = StatusSource.SELF)
            }
            Resource.Success(if (query.from == query.to) own.take(1) else own)
        }
        val vm = started()
        settleUntil { vm.uiState.value.leave != null }
        val effects = record(vm.effect)

        vm.cancelLeave()
        settleUntil { harness.repository.cancelledDates.size == 2 }
        settle()

        assertEquals(listOf(TODAY, "2026-08-01"), harness.repository.cancelledDates)
        val toast = effects.filterIsInstance<AttendanceEffect.ShowToast>().last()
        assertEquals("Laporan Izin dibatalkan.", toast.message)
    }

    @Test
    fun `a withdrawal stops at the first day the server refuses`() = harness.attendanceTest {
        harness.repository.historyAnswer = { query ->
            val own = listOf(TODAY, "2026-08-01").map { date ->
                attendanceRecord(id = date, date = date, outcome = AttendanceOutcome.EXCUSED, checkInAt = null, statusSource = StatusSource.SELF)
            }
            Resource.Success(if (query.from == query.to) own.take(1) else own)
        }
        harness.repository.cancelAnswer = { Resource.Error("Tanggal sudah lewat. (E-170057)") }
        val vm = started()
        settleUntil { vm.uiState.value.leave != null }
        val effects = record(vm.effect)

        vm.cancelLeave()
        settleUntil { effects.any { it is AttendanceEffect.ShowToast } }

        assertEquals(listOf(TODAY), harness.repository.cancelledDates)
        assertEquals(
            "Tanggal sudah lewat. (E-170057)",
            effects.filterIsInstance<AttendanceEffect.ShowToast>().last().message
        )
    }

    @Test
    fun `a letter's status names the letter and cannot be withdrawn here`() = harness.attendanceTest {
        harness.repository.historyAnswer = {
            Resource.Success(
                listOf(
                    attendanceRecord(
                        outcome = AttendanceOutcome.OFFICIAL_DUTY,
                        checkInAt = null,
                        statusSource = StatusSource.LETTER,
                        letterNumber = "ST/041/IX/2026"
                    )
                )
            )
        }

        val vm = started()
        settleUntil { vm.uiState.value.leave != null }

        val leave = vm.uiState.value.leave!!
        assertEquals("ST/041/IX/2026", leave.letterNumber)
        assertFalse(leave.canCancel)
        assertEquals("Jumat, 31 Juli 2026", leave.dateRange)

        vm.cancelLeave()
        settle()
        assertTrue(harness.repository.cancelledDates.isEmpty())
    }

    @Test
    fun `an ordinary day has no leave card`() = harness.attendanceTest {
        harness.repository.historyAnswer = { Resource.Success(listOf(attendanceRecord())) }

        val vm = started()
        settleUntil { vm.uiState.value.todayRecord != null }

        assertNull(vm.uiState.value.leave)
    }

    // ---- the location permission ----

    @Test
    fun `a refused location permission is remembered until it is granted`() = harness.attendanceTest {
        val vm = harness.build()
        settle()

        vm.onLocationPermissionDenied()
        assertTrue(vm.uiState.value.isLocationPermissionMissing)

        vm.onLocationPermissionGranted()
        assertFalse(vm.uiState.value.isLocationPermissionMissing)
    }
}
