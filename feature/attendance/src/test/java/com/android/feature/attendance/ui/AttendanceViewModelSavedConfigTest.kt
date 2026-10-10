package com.android.feature.attendance.ui

import com.android.core.common.Resource
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.AttendanceViewModelHarness
import com.android.feature.attendance.SERVER_TIME
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.attendanceTest
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.usecase.ClockReading
import com.android.feature.attendance.record
import com.android.feature.attendance.settle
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
 * Presensi opened without a connection (SG-199, KB SG-A-12 rule 103): today's saved answer is drawn
 * as if it had just landed — but only for a read that never reached the server, only with nothing
 * on screen, and only when the answer is for the phone's today.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelSavedConfigTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = AttendanceViewModelHarness()

    /** The harness's honest phone reads [SERVER_TIME] on its wall clock, give or take seconds. */
    private val serverMillis = Instant.parse(SERVER_TIME).toEpochMilli()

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

    private fun List<AttendanceEffect>.toasts() = filterIsInstance<AttendanceEffect.ShowToast>()

    private val offline = Resource.Error<com.android.feature.attendance.domain.model.AttendanceConfig>(
        "Masalah koneksi internet",
        isOffline = true
    )

    /**
     * An answer that arrived [hoursAgo] before the harness's "now", on the same boot of an honest
     * phone — both clocks moved together since.
     */
    private fun savedToday(hoursAgo: Long = 2, slotId: String = "slot-saved"): SavedAttendanceConfig {
        val gap = hoursAgo * 60 * 60_000L
        return SavedAttendanceConfig(
            config = attendanceConfig(
                serverTime = Instant.ofEpochMilli(serverMillis - gap).toString(),
                slots = listOf(attendanceSlot(slotId = slotId, state = SlotState.CHECK_IN))
            ),
            receivedAt = ClockReading(wallMillis = serverMillis - gap, elapsedMillis = 50_000_000L - gap, bootCount = 7)
        )
    }

    private fun TestScope.opened(): Pair<AttendanceViewModel, List<AttendanceEffect>> {
        val vm = harness.build()
        val effects = record(vm.effect)
        settle()
        return vm to effects
    }

    @Test
    fun `offline, Presensi opens on today's saved answer with no card and no toast`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = savedToday()

        val (vm, effects) = opened()

        val state = vm.uiState.value
        assertEquals("slot-saved", state.activeSlot?.slotId)
        assertEquals(SlotState.CHECK_IN, state.activeSlot?.state)
        assertNull(state.configError)
        assertFalse(state.isConfigUnavailable)
        assertTrue(state.hasLoadedConfig)
        assertTrue(effects.toasts().isEmpty())
    }

    @Test
    fun `a timeout opens on the saved answer the same way`() = harness.attendanceTest {
        harness.repository.configAnswer = {
            Resource.Error(
                "Server lama merespons. Jaringan Anda mungkin lambat — coba muat ulang sebentar lagi.",
                isOffline = true
            )
        }
        harness.repository.savedConfig = savedToday()

        val (vm, _) = opened()

        assertEquals("slot-saved", vm.uiState.value.activeSlot?.slotId)
        assertNull(vm.uiState.value.configError)
    }

    /** A refusal is the server's own word; a saved answer cannot overrule it. */
    @Test
    fun `a server refusal still shows Gagal memuat even with an answer saved`() = harness.attendanceTest {
        harness.repository.configAnswer = { Resource.Error("Terjadi kesalahan server") }
        harness.repository.savedConfig = savedToday()

        val (vm, effects) = opened()

        assertEquals("Terjadi kesalahan server", vm.uiState.value.configError)
        assertTrue(vm.uiState.value.isConfigUnavailable)
        assertNull(vm.uiState.value.config)
        assertTrue(effects.toasts().isEmpty())
    }

    /** Yesterday's slot and its state are not today's. */
    @Test
    fun `an answer saved on another date is not shown`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = savedToday(hoursAgo = 24)

        val (vm, _) = opened()

        assertEquals("Masalah koneksi internet", vm.uiState.value.configError)
        assertNull(vm.uiState.value.config)
    }

    @Test
    fun `with nothing saved the failure card stays`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = null

        val (vm, _) = opened()

        assertEquals("Masalah koneksi internet", vm.uiState.value.configError)
    }

    /** What the server already sent this session is its latest word; a saved copy could only be older. */
    @Test
    fun `a failed refresh over a loaded screen keeps the server's answer`() = harness.attendanceTest {
        harness.repository.configAnswer = { call ->
            if (call == 1) Resource.Success(attendanceConfig(slots = listOf(attendanceSlot(slotId = "slot-live"))))
            else offline
        }
        harness.repository.savedConfig = savedToday(slotId = "slot-saved")
        val (vm, effects) = opened()

        vm.refresh()
        settle()

        assertEquals("slot-live", vm.uiState.value.activeSlot?.slotId)
        assertEquals(
            listOf("Masalah koneksi internet"),
            effects.toasts().filter { it.type == ToastType.ERROR }.map { it.message }
        )
    }

    /**
     * The saved answer is read against the moment it arrived, so a tap made from it hours later on an
     * honest phone goes through the offline queue exactly as it does today — queued, waiting, and not
     * flagged as a hand-set clock merely because the server's time in it is old.
     */
    @Test
    fun `a punch from the saved answer is queued unflagged, as it is today`() = harness.attendanceTest {
        harness.repository.configAnswer = { offline }
        harness.repository.savedConfig = savedToday(hoursAgo = 3)
        harness.repository.checkInAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val (vm, effects) = opened()
        vm.onLocationPermissionGranted()
        settle()

        vm.clockIn()
        settle()

        val queued = harness.offlineQueueStore.getAll().single()
        assertEquals("slot-saved", queued.slotId)
        assertTrue(queued.isCheckIn)
        assertFalse(queued.isClockChanged)
        assertEquals(ToastType.WARNING, effects.toasts().last().type)
    }
}
