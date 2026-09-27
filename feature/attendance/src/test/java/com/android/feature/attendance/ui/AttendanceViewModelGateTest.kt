package com.android.feature.attendance.ui

import com.android.core.common.Resource
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.AttendanceViewModelHarness
import com.android.feature.attendance.attendanceTest
import com.android.feature.attendance.CHECK_IN_AT
import com.android.feature.attendance.CHECK_OUT_AT
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.insideZone
import com.android.feature.attendance.mockLocation
import com.android.feature.attendance.outsideZone
import com.android.feature.attendance.record
import com.android.feature.attendance.settle
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.util.LocationService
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The two punch gates, which have one zone rule between them (KB SG-A-12 rule 34).
 *
 * An arrival from outside the zone used to be let through with a declared reason. SG-104 took the
 * status off the punch, so both `isClockInEnabled` and `isClockOutEnabled` now accept only the zone.
 * Everything here goes through `clockIn()` / `clockOut()` rather than through the two booleans:
 * `performClockIn` deliberately does not gate on them, and a test that asserted on the flags alone
 * would pin the half that isn't doing the refusing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelGateTest {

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

    private fun withSlot(slot: AttendanceSlot) {
        harness.repository.configAnswer = { Resource.Success(attendanceConfig(slots = listOf(slot))) }
    }

    /** The screen as it stands once the config and a first location fix have both landed. */
    private fun TestScope.started(): AttendanceViewModel = harness.build().also {
        settle()
        it.onLocationPermissionGranted()
        settle()
    }

    private fun List<AttendanceEffect>.toasts() = filterIsInstance<AttendanceEffect.ShowToast>()

    // ---- what enables each gate ----

    @Test
    fun `an arrival from inside the zone is enabled, and the departure gate stays shut`() = harness.attendanceTest {
        val state = started().uiState.value

        assertTrue(state.isUserInsideZone)
        assertTrue(state.isClockInEnabled)
        assertFalse(state.isClockOutEnabled)
    }

    @Test
    fun `an arrival from outside the zone is enabled by nothing at all`() = harness.attendanceTest {
        harness.locationAnswer = { outsideZone() }
        val vm = started()

        assertFalse(vm.uiState.value.isUserInsideZone)
        assertFalse(vm.uiState.value.isClockInEnabled)
    }

    @Test
    fun `a departure from outside the zone is enabled by nothing at all`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))
        harness.locationAnswer = { outsideZone() }
        val vm = started()

        assertFalse(vm.uiState.value.isClockOutEnabled)
    }

    @Test
    fun `a departure from inside the zone is enabled`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))

        val state = started().uiState.value

        assertTrue(state.isClockOutEnabled)
        assertFalse(state.isClockInEnabled)
    }

    @Test
    fun `a fix that comes back inside the zone opens the gate again`() = harness.attendanceTest {
        harness.locationAnswer = { call -> if (call == 1) outsideZone() else insideZone() }
        val vm = started()
        assertFalse(vm.uiState.value.isClockInEnabled)

        vm.retryLocation()
        settle()

        assertTrue(vm.uiState.value.isUserInsideZone)
        assertTrue(vm.uiState.value.isClockInEnabled)
    }

    // ---- the ordered refusal catalogue ----

    @Test
    fun `a mock location is the first thing either gate says`() = harness.attendanceTest {
        harness.locationAnswer = { mockLocation() }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals(LocationService.MOCK_LOCATION_ERROR_MESSAGE, effects.toasts().last().message)
        assertTrue(harness.repository.checkInRequests.isEmpty())
    }

    @Test
    fun `no location at all is the second`() = harness.attendanceTest {
        val vm = harness.build()
        settle()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Lokasi belum tersedia", effects.toasts().last().message)
        assertEquals(0, harness.locationCalls)
    }

    /**
     * The order is the point: this slot is both already punched and CLOSED, and what the reader
     * needs to hear is that the punch is done, not that a window they no longer need has shut.
     */
    @Test
    fun `a punch already made outranks a window that has closed`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CLOSED, checkInAt = CHECK_IN_AT))
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Anda sudah presensi masuk hari ini", effects.toasts().last().message)
    }

    @Test
    fun `a window that has closed says so`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CLOSED))
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Presensi masuk sudah ditutup", effects.toasts().last().message)
    }

    /** A different sentence from the one above, because it is a different problem: wait, don't give up. */
    @Test
    fun `a window that has not opened yet reads differently from one that has closed`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.NOT_OPEN))
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Presensi masuk belum dibuka", effects.toasts().last().message)
    }

    @Test
    fun `the departure gate has its own wording for each of those`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.DONE, checkInAt = CHECK_IN_AT, checkOutAt = CHECK_OUT_AT))
        val vm = started()
        val effects = record(vm.effect)

        vm.clockOut()
        settle()

        assertEquals("Anda sudah presensi keluar hari ini", effects.toasts().last().message)
    }

    @Test
    fun `a departure window that has not opened says so in its own words`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.NOT_OPEN, checkInAt = CHECK_IN_AT))
        val vm = started()
        val effects = record(vm.effect)

        vm.clockOut()
        settle()

        assertEquals("Belum waktunya presensi keluar", effects.toasts().last().message)
    }

    // ---- the outside-zone refusals, per gate ----

    /**
     * No status to pick any more (SG-104): the arrival is refused, and the reader who cannot come in
     * is pointed at the way to file Izin or Sakit instead.
     */
    @Test
    fun `an arrival from outside the zone is refused and points at filing an absence`() = harness.attendanceTest {
        harness.locationAnswer = { outsideZone() }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        val toast = effects.toasts().last()
        assertEquals(
            "Presensi masuk harus dilakukan dari dalam area sekolah. " +
                "Tidak bisa hadir? Ajukan izin lewat tombol di bawah.",
            toast.message
        )
        assertEquals(ToastType.WARNING, toast.type)
        assertTrue(harness.repository.checkInRequests.isEmpty())
    }

    @Test
    fun `an arrival from outside the zone by a reader who may file nothing is told only where to punch from`() =
        harness.attendanceTest {
            harness.repository.configAnswer = { Resource.Success(attendanceConfig(submittableStatuses = emptyList())) }
            harness.locationAnswer = { outsideZone() }
            val vm = started()
            val effects = record(vm.effect)

            vm.clockIn()
            settle()

            assertEquals(
                "Presensi masuk harus dilakukan dari dalam area sekolah.",
                effects.toasts().last().message
            )
        }

    /**
     * A departure has one rule and no bypass, so this says where the punch has to be made from. The
     * day is not lost, and that is said whenever there is a morning punch to say it about.
     */
    @Test
    fun `a departure from outside the zone reassures the reader their day is still recorded`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))
        harness.locationAnswer = { outsideZone() }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockOut()
        settle()

        val toast = effects.toasts().last()
        assertEquals(
            "Presensi pulang harus dilakukan dari dalam area sekolah. Kehadiran hari ini tetap tercatat.",
            toast.message
        )
        assertEquals(ToastType.WARNING, toast.type)
        assertTrue(harness.repository.checkOutRequests.isEmpty())
    }

    /** With nothing recorded at all, the reassurance would be a lie, so it is left unsaid. */
    @Test
    fun `a departure with no arrival behind it is told only where to punch from`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT))
        harness.locationAnswer = { outsideZone() }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockOut()
        settle()

        assertEquals(
            "Presensi pulang harus dilakukan dari dalam area sekolah.",
            effects.toasts().last().message
        )
    }

    // ---- the photo the schedule demands ----

    @Test
    fun `a slot whose policy requires a photo refuses a punch without one`() = harness.attendanceTest {
        withSlot(attendanceSlot(photoPolicy = PhotoPolicy.REQUIRED))
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        val toast = effects.toasts().last()
        assertEquals("Foto wajib diambil untuk presensi ini", toast.message)
        assertEquals(ToastType.ERROR, toast.type)
        assertTrue(harness.repository.checkInRequests.isEmpty())
    }

    // ---- location, and what it puts on screen ----

    @Test
    fun `a denied permission ends the initial load rather than leaving the spinner up`() = harness.attendanceTest {
        val vm = harness.build()
        settle()

        vm.onLocationPermissionDenied()

        val state = vm.uiState.value
        assertEquals(LocationFetchState.Error, state.locationState)
        assertTrue(state.hasLoadedLocation)
        assertFalse(state.isInitialLoading)
        assertEquals("Izin lokasi diperlukan untuk presensi", state.locationErrorMessage)
    }

    @Test
    fun `a fix from a mock provider raises the dialog alongside the toast, and the dialog can be dismissed`() = harness.attendanceTest {
        harness.locationAnswer = { mockLocation() }
        val vm = harness.build()
        settle()
        val effects = record(vm.effect)

        vm.retryLocation()
        settle()

        val state = vm.uiState.value
        assertTrue(state.isMockLocationDetected)
        assertTrue(state.showMockLocationDialog)
        assertEquals(LocationService.MOCK_LOCATION_ERROR_MESSAGE, effects.toasts().last().message)
        assertEquals(ToastType.ERROR, effects.toasts().last().type)

        vm.dismissMockLocationDialog()
        assertFalse(vm.uiState.value.showMockLocationDialog)
    }

    @Test
    fun `an ordinary location failure is a toast and no dialog`() = harness.attendanceTest {
        harness.locationAnswer = { Resource.Error("Tidak dapat mengambil lokasi. Pastikan GPS aktif dan coba lagi.") }
        val vm = harness.build()
        settle()
        val effects = record(vm.effect)

        vm.retryLocation()
        settle()

        val state = vm.uiState.value
        assertFalse(state.isMockLocationDetected)
        assertFalse(state.showMockLocationDialog)
        assertTrue(state.hasLoadedLocation)
        assertEquals(LocationFetchState.Error, state.locationState)
        assertEquals("Tidak dapat mengambil lokasi. Pastikan GPS aktif dan coba lagi.", effects.toasts().last().message)
    }

    // ---- what the reader may file instead ----

    /** Exactly the server's list, which it already narrowed by role. */
    @Test
    fun `the statuses on offer are the config's own`() = harness.attendanceTest {
        val vm = started()

        assertEquals(
            listOf("EXCUSED", "SICK"),
            vm.uiState.value.submittableStatuses.map { it.status.name }
        )
        assertTrue(vm.uiState.value.canReportAbsence)
    }
}
