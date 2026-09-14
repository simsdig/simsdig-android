package com.android.feature.attendance.ui

import com.android.core.common.Resource
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.AttendanceViewModelHarness
import com.android.feature.attendance.attendanceTest
import com.android.feature.attendance.CHECK_IN_AT
import com.android.feature.attendance.CHECK_OUT_AT
import com.android.feature.attendance.SCHOOL_TIME_ZONE
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.record
import com.android.feature.attendance.settle
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * What `/me/config` is allowed to do to the screen: which of its slots the screen works, when its
 * failure is a card rather than a toast, and which of two answers in flight is allowed to write.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelConfigTest {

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

    private fun TestScope.started(): AttendanceViewModel = harness.build().also { settle() }

    private fun List<AttendanceEffect>.toasts() = filterIsInstance<AttendanceEffect.ShowToast>()

    // ---- the staleness guard ----

    /**
     * A slow attempt that finally gives up is not merely the less preferred answer — it is not
     * allowed to write at all. Its failure branch used to run anyway, and the toast there is gated
     * on a flag a newer, successful load had already cleared, so the reader was told "Masalah
     * koneksi internet" over a fully loaded screen up to a minute after the fact.
     */
    @Test
    fun `a config load that a newer one overtook neither writes nor toasts`() = harness.attendanceTest {
        val slow = CompletableDeferred<Unit>()
        harness.repository.configGates[1] = slow
        harness.repository.configAnswer = { call ->
            if (call == 1) Resource.Error("Masalah koneksi internet")
            else Resource.Success(attendanceConfig(slots = listOf(attendanceSlot(slotId = "slot-fresh"))))
        }

        val vm = harness.build()
        settle()
        val effects = record(vm.effect)

        vm.refresh()
        settle()
        assertEquals("slot-fresh", vm.uiState.value.activeSlot?.slotId)

        slow.complete(Unit)
        settle()

        assertEquals("slot-fresh", vm.uiState.value.activeSlot?.slotId)
        assertNull(vm.uiState.value.configError)
        assertTrue(effects.toasts().none { it.type == ToastType.ERROR })
    }

    // ---- how a failure is reported ----

    /**
     * With nothing to fall back on there is no slot, so the button is inert whatever the reader
     * does. That has to be said in place and stay, rather than vanish with a toast.
     */
    @Test
    fun `a first load that fails states its reason on the screen instead of in a toast`() = harness.attendanceTest {
        harness.repository.configAnswer = { Resource.Error("Masalah koneksi internet") }

        val vm = harness.build()
        val effects = record(vm.effect)
        settle()

        assertEquals("Masalah koneksi internet", vm.uiState.value.configError)
        assertTrue(vm.uiState.value.isConfigUnavailable)
        assertTrue(effects.toasts().isEmpty())
    }

    /** Everything on a config already loaded is still true, and the reader can still punch. */
    @Test
    fun `a failed refresh over a loaded screen stays a toast`() = harness.attendanceTest {
        harness.repository.configAnswer = { call ->
            if (call == 1) Resource.Success(attendanceConfig())
            else Resource.Error("Masalah koneksi internet")
        }
        val vm = started()
        val effects = record(vm.effect)

        vm.refresh()
        settle()

        assertNotNull(vm.uiState.value.config)
        assertNull(vm.uiState.value.configError)
        assertFalse(vm.uiState.value.isConfigUnavailable)
        assertEquals(
            listOf("Masalah koneksi internet"),
            effects.toasts().filter { it.type == ToastType.ERROR }.map { it.message }
        )
    }

    /**
     * The refetch a punch fires lands on a screen the punch response has already made correct, so a
     * connection toast a second after "Berhasil presensi masuk" only reads as a contradiction of it.
     */
    @Test
    fun `the refetch after a punch fails quietly`() = harness.attendanceTest {
        harness.repository.configAnswer = { call ->
            if (call == 1) Resource.Success(attendanceConfig())
            else Resource.Error("Masalah koneksi internet")
        }
        val vm = started()
        vm.onLocationPermissionGranted()
        settle()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals(listOf(ToastType.SUCCESS), effects.toasts().map { it.type })
        assertNull(vm.uiState.value.configError)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    // ---- which slot the screen works ----

    /**
     * Today is assumed to surface one DAILY slot, but a multi-shift schedule or a stray test slot
     * makes index 0 a guess — and the wrong guess shows one slot's status while the actionable one
     * sits unused in the array.
     */
    @Test
    fun `an actionable DAILY slot is preferred over array order`() = harness.attendanceTest {
        harness.repository.configAnswer = {
            Resource.Success(
                attendanceConfig(
                    slots = listOf(
                        attendanceSlot(slotId = "slot-closed", code = "PAGI", state = SlotState.CLOSED),
                        attendanceSlot(slotId = "slot-open", code = "SIANG", state = SlotState.CHECK_IN)
                    )
                )
            )
        }

        assertEquals("slot-open", started().uiState.value.activeSlot?.slotId)
    }

    /** With no actionable DAILY slot, any DAILY one still beats a PRAYER slot that is open. */
    @Test
    fun `a DAILY slot is preferred over a PRAYER slot that happens to be actionable`() = harness.attendanceTest {
        harness.repository.configAnswer = {
            Resource.Success(
                attendanceConfig(
                    slots = listOf(
                        attendanceSlot(slotId = "slot-prayer", code = "DZUHUR", kind = SlotKind.PRAYER, state = SlotState.CHECK_IN),
                        attendanceSlot(slotId = "slot-daily", code = "HARIAN", state = SlotState.DONE)
                    )
                )
            )
        }

        assertEquals("slot-daily", started().uiState.value.activeSlot?.slotId)
    }

    /**
     * A landed departure leaves the actionable set (CHECK_OUT to DONE), so array order could then
     * hand the screen a different slot whose checkOutAt is null — reverting the punch just confirmed.
     */
    @Test
    fun `the slot just punched outranks the one array order would pick next`() = harness.attendanceTest {
        val morning = attendanceSlot(
            slotId = "slot-morning",
            code = "PAGI",
            state = SlotState.CHECK_OUT,
            checkInAt = CHECK_IN_AT
        )
        val afternoon = attendanceSlot(slotId = "slot-afternoon", code = "SIANG", state = SlotState.CHECK_IN)
        harness.repository.configAnswer = { call ->
            if (call == 1) {
                Resource.Success(attendanceConfig(slots = listOf(morning, afternoon)))
            } else {
                Resource.Success(
                    attendanceConfig(
                        slots = listOf(morning.copy(state = SlotState.DONE), afternoon)
                    )
                )
            }
        }
        harness.repository.checkOutAnswer = {
            Resource.Success(attendanceRecord(slotId = "slot-morning", checkOutAt = CHECK_OUT_AT))
        }

        val vm = started()
        vm.onLocationPermissionGranted()
        settle()
        vm.clockOut()
        settle()

        assertEquals("slot-morning", vm.uiState.value.activeSlot?.slotId)
        assertTrue(vm.uiState.value.hasClockedOut)
        assertEquals("16:00", vm.uiState.value.clockOutTime)
    }

    /**
     * The confirmed punch fills nulls only, so a server-side correction — a manual override
     * rewriting the time — still lands rather than being papered over with what this client was told
     * a moment earlier.
     */
    @Test
    fun `a stamp the refetched config carries wins over the one the punch confirmed`() = harness.attendanceTest {
        val corrected = "2026-07-31T09:30:00Z"
        harness.repository.configAnswer = { call ->
            val slot = attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT)
            if (call == 1) Resource.Success(attendanceConfig(slots = listOf(slot)))
            else Resource.Success(attendanceConfig(slots = listOf(slot.copy(state = SlotState.DONE, checkOutAt = corrected))))
        }
        harness.repository.checkOutAnswer = { Resource.Success(attendanceRecord(checkOutAt = CHECK_OUT_AT)) }

        val vm = started()
        vm.onLocationPermissionGranted()
        settle()
        vm.clockOut()
        settle()

        assertEquals("17:30", vm.uiState.value.clockOutTime)
    }

    // ---- the zone the screen reads its clock in ----

    @Test
    fun `punch stamps are formatted in the school's timezone, not the device's`() = harness.attendanceTest {
        harness.repository.configAnswer = {
            Resource.Success(
                attendanceConfig(
                    timeZone = SCHOOL_TIME_ZONE,
                    slots = listOf(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))
                )
            )
        }

        assertEquals("09:05", started().uiState.value.clockInTime)
    }

    /** A timezone the JVM has never heard of costs the device's zone, never an exception. */
    @Test
    fun `a garbage timezone falls back to the device's own`() = harness.attendanceTest {
        harness.repository.configAnswer = {
            Resource.Success(
                attendanceConfig(
                    timeZone = "Bukan/Zona",
                    slots = listOf(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))
                )
            )
        }
        val onThisDevice = OffsetDateTime.parse(CHECK_IN_AT)
            .atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm", Locale("id", "ID")))

        assertEquals(onThisDevice, started().uiState.value.clockInTime)
    }

    // ---- the initial spinner ----

    @Test
    fun `the initial load ends only once the config and the location have both landed`() = harness.attendanceTest {
        val vm = started()

        assertTrue(vm.uiState.value.hasLoadedConfig)
        assertFalse(vm.uiState.value.hasLoadedLocation)
        assertTrue(vm.uiState.value.isInitialLoading)

        vm.onLocationPermissionGranted()
        settle()

        assertTrue(vm.uiState.value.hasLoadedLocation)
        assertFalse(vm.uiState.value.isInitialLoading)
    }

    // ---- what a granted permission re-fetches ----

    /**
     * The permission gate reports its grant on every entry, so this used to open a second config
     * request on top of the one init had started a moment earlier — two racing answers, one of which
     * lands on a screen the other has already settled.
     */
    @Test
    fun `a granted permission fetches the location and leaves a loaded config alone`() = harness.attendanceTest {
        val vm = started()

        vm.onLocationPermissionGranted()
        settle()

        assertEquals(1, harness.repository.configCalls)
        assertEquals(1, harness.locationCalls)
    }

    @Test
    fun `a granted permission does re-fetch a config the first attempt never delivered`() = harness.attendanceTest {
        harness.repository.configAnswer = { call ->
            if (call == 1) Resource.Error("Masalah koneksi internet") else Resource.Success(attendanceConfig())
        }
        val vm = started()

        vm.onLocationPermissionGranted()
        settle()

        assertEquals(2, harness.repository.configCalls)
        assertNotNull(vm.uiState.value.config)
        assertNull(vm.uiState.value.configError)
    }

    // ---- identity ----

    @Test
    fun `the cached userType decides the role, and only the wording that follows from it`() = harness.attendanceTest {
        harness.userType = "teacher"
        harness.userName = "Sri Wahyuni"

        val state = started().uiState.value

        assertEquals(AttendanceRole.TEACHER, state.role)
        assertEquals("teacher", state.userType)
        assertEquals("Sri Wahyuni", state.userName)
    }

    @Test
    fun `no cached userType at all still opens the screen, on neutral copy`() = harness.attendanceTest {
        harness.userType = null
        harness.userName = null

        assertEquals(AttendanceRole.OTHER, started().uiState.value.role)
    }

    // ---- pull to refresh ----

    /**
     * The card's retry button and the pull gesture reach this from two places. Stacking them only
     * multiplies requests all but one of which is thrown away, while whichever finishes first clears
     * the spinner out from under the others.
     */
    @Test
    fun `a refresh already running is the same refresh`() = harness.attendanceTest {
        val inFlight = CompletableDeferred<Unit>()
        harness.repository.configGates[2] = inFlight
        val vm = started()

        vm.refresh()
        settle()
        assertTrue(vm.uiState.value.isRefreshing)

        vm.refresh()
        settle()
        assertEquals(2, harness.repository.configCalls)

        inFlight.complete(Unit)
        settle()
        assertFalse(vm.uiState.value.isRefreshing)
    }
}
