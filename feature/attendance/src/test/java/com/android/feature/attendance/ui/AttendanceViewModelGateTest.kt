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
import com.android.feature.attendance.studentReasons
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The two punch gates, which are deliberately not symmetric.
 *
 * A reason justifies an *arrival* made from outside the zone and nothing at all justifies a
 * departure made from outside it (CR-611), so `isClockInEnabled` accepts
 * `isUserInsideZone || selectedReason != null` while `isClockOutEnabled` accepts only the zone.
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
    fun `an arrival from outside the zone is enabled by a declared status`() = harness.attendanceTest {
        harness.locationAnswer = { outsideZone() }
        val vm = started()

        assertFalse(vm.uiState.value.isUserInsideZone)
        assertFalse(vm.uiState.value.isClockInEnabled)

        vm.onReasonSelected(studentReasons().first())

        assertTrue(vm.uiState.value.isClockInEnabled)
    }

    /**
     * `/me/check-out` rejects `reasonCode` outright (E-170034), so enabling the button on a reason
     * would only produce a 422 the reader can do nothing about.
     */
    @Test
    fun `a departure from outside the zone is enabled by nothing at all`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))
        harness.locationAnswer = { outsideZone() }
        val vm = started()

        vm.onReasonSelected(studentReasons().first())

        assertFalse(vm.uiState.value.isClockOutEnabled)
    }

    @Test
    fun `a departure from inside the zone is enabled`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))

        val state = started().uiState.value

        assertTrue(state.isClockOutEnabled)
        assertFalse(state.isClockInEnabled)
    }

    /**
     * A fix that lands back inside the fence takes the declaration with it: there is nothing left to
     * justify, and a stale reason would otherwise ride along into the payload.
     */
    @Test
    fun `a fix that comes back inside the zone drops the reason and its note`() = harness.attendanceTest {
        harness.locationAnswer = { call -> if (call == 1) outsideZone() else insideZone() }
        val vm = started()
        vm.onReasonSelected(studentReasons().first())
        vm.onReasonNoteChanged("rapat di dinas")

        vm.retryLocation()
        settle()

        assertTrue(vm.uiState.value.isUserInsideZone)
        assertNull(vm.uiState.value.selectedReason)
        assertEquals("", vm.uiState.value.reasonNote)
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

    @Test
    fun `an arrival from outside the zone asks for a status rather than refusing outright`() = harness.attendanceTest {
        harness.locationAnswer = { outsideZone() }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        val toast = effects.toasts().last()
        assertEquals("Pilih status presensi terlebih dahulu", toast.message)
        assertEquals(ToastType.WARNING, toast.type)
        assertTrue(harness.repository.checkInRequests.isEmpty())
    }

    /**
     * A departure has one rule and no bypass, so this says where the punch has to be made from
     * rather than pointing at a picker whose result would come back 422. The day is not lost, and
     * that is said whenever there is a morning punch to say it about.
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

    // ---- the photo the slot, or the declaration, demands ----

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

    /**
     * The one place the app is deliberately stricter than the contract: Izin leaves
     * `requiresEvidence` false, and the school still wants a photo behind every claim to be
     * elsewhere. Being stricter is safe in this direction only — a punch this blocks would have been
     * accepted, never the reverse.
     */
    @Test
    fun `declaring a status demands a photo even when the catalogue row does not`() = harness.attendanceTest {
        harness.locationAnswer = { outsideZone() }
        val vm = started()
        val izin = studentReasons().single { it.code == "PERMIT" }
        assertFalse(izin.requiresEvidence)
        vm.onReasonSelected(izin)
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertTrue(vm.uiState.value.isPhotoRequired)
        assertEquals("Foto wajib diambil untuk presensi ini", effects.toasts().last().message)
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

    // ---- the reason sheet ----

    /**
     * The sheet writes straight through to state, so opening or dismissing it never discards a
     * half-finished note. The catalogue it renders is the server's own, verbatim.
     */
    @Test
    fun `the picker is a view over state, and dismissing it keeps what was typed`() = harness.attendanceTest {
        harness.locationAnswer = { outsideZone() }
        val vm = started()

        vm.openReasonPicker()
        assertTrue(vm.uiState.value.isReasonSheetVisible)
        assertEquals(studentReasons(), vm.uiState.value.selectableReasons)

        vm.onReasonNoteChanged("mengantar ke rumah sakit")
        vm.dismissReasonPicker()

        assertFalse(vm.uiState.value.isReasonSheetVisible)
        assertEquals("mengantar ke rumah sakit", vm.uiState.value.reasonNote)
    }
}
