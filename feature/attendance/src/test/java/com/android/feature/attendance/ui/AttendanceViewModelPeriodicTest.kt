package com.android.feature.attendance.ui

import com.android.core.common.Resource
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.AttendanceViewModelHarness
import com.android.feature.attendance.USER_ID
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.attendanceTest
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.outsideZone
import com.android.feature.attendance.record
import com.android.feature.attendance.settle
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.slotWindow
import com.android.feature.attendance.worker.PeriodicReminderPlan
import io.mockk.every
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The periodic tap (KB SG-A-12 rules 17, 18 and 90): asked for in every period of the school day,
 * held to the punch's own zone and photo rules, never queued offline — and its reminder planned from
 * the day's config so it reaches a closed app.
 *
 * `/me/config` does not send the interval yet (Core spec, Known gaps), so these feed it the field the
 * server's own code reads. The fixture day is 09:00 WITA with school hours 07:00 to 16:00.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelPeriodicTest {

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

    private fun periodicEvery(
        minutes: Int?,
        photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL,
        state: SlotState = SlotState.NOT_OPEN,
        requiresCheckOut: Boolean = true,
        checkInAt: String? = null,
        checkOutAt: String? = null
    ) {
        harness.repository.configAnswer = {
            Resource.Success(
                attendanceConfig(
                    slots = listOf(
                        attendanceSlot(
                            state = state,
                            photoPolicy = photoPolicy,
                            requiresCheckOut = requiresCheckOut,
                            checkInAt = checkInAt,
                            checkOutAt = checkOutAt,
                            window = slotWindow(periodicTapIntervalMinutes = minutes)
                        )
                    )
                )
            )
        }
    }

    /** What the reminder was last told, "schedule" or "cancel": the plan follows the day as it loads. */
    private fun reminderCalls(): List<String> {
        val calls = mutableListOf<String>()
        every { harness.periodicReminderScheduler.schedule(any()) } answers { calls += "schedule" }
        every { harness.periodicReminderScheduler.cancel() } answers { calls += "cancel" }
        return calls
    }

    private fun TestScope.started(): AttendanceViewModel = harness.build().also {
        settle()
        it.onLocationPermissionGranted()
        settle()
    }

    private fun List<AttendanceEffect>.toasts() = filterIsInstance<AttendanceEffect.ShowToast>()

    @Test
    fun `a schedule with an interval asks for a tap in the period the day is in`() = harness.attendanceTest {
        periodicEvery(30)

        val state = started().uiState.value

        val period = state.currentPeriod!!
        // 09:00 is the start of the fifth half hour after 07:00.
        assertEquals(4, period.index)
        assertEquals(18, period.count)
        assertFalse(state.isCurrentPeriodTapped)
    }

    @Test
    fun `a tap is sent with the fix and the screen stops asking for this period`() = harness.attendanceTest {
        periodicEvery(30)
        val vm = started()
        val effects = record(vm.effect)
        vm.onMemoChanged("pos depan")

        vm.periodicTap()
        settle()

        val request = harness.repository.periodicTapRequests.single()
        assertEquals("slot-1", request.slotId)
        assertEquals("pos depan", request.note)
        assertTrue(vm.uiState.value.isCurrentPeriodTapped)
        assertEquals(1, vm.uiState.value.periodicMet)
        assertEquals(16, vm.uiState.value.periodicRequired)
        val toast = effects.toasts().last()
        assertEquals("Tap berkala pukul 09:00 tercatat (1 dari 16 periode)", toast.message)
        assertEquals(ToastType.SUCCESS, toast.type)
        // A tap is never a punch.
        assertTrue(harness.repository.checkInRequests.isEmpty())
    }

    @Test
    fun `a tap from outside the zone is refused on the device`() = harness.attendanceTest {
        periodicEvery(30)
        harness.locationAnswer = { outsideZone() }
        val vm = started()
        val effects = record(vm.effect)

        vm.periodicTap()
        settle()

        assertTrue(harness.repository.periodicTapRequests.isEmpty())
        assertEquals("Tap berkala harus dilakukan dari dalam area sekolah.", effects.toasts().last().message)
    }

    @Test
    fun `a schedule that demands a photo will not take a tap without one`() = harness.attendanceTest {
        periodicEvery(30, photoPolicy = PhotoPolicy.REQUIRED)
        val vm = started()
        val effects = record(vm.effect)

        vm.periodicTap()
        settle()

        assertTrue(harness.repository.periodicTapRequests.isEmpty())
        assertEquals("Foto wajib diambil untuk tap berkala ini", effects.toasts().last().message)
    }

    @Test
    fun `a tap with no connection is not kept for later`() = harness.attendanceTest {
        periodicEvery(30)
        harness.repository.periodicTapAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = started()
        val effects = record(vm.effect)

        vm.periodicTap()
        settle()

        assertTrue(harness.offlineQueueStore.getAll().isEmpty())
        assertFalse(vm.uiState.value.isCurrentPeriodTapped)
        assertTrue(effects.toasts().last().message.startsWith("Tidak ada koneksi. Tap berkala"))
    }

    @Test
    fun `a tap the server refuses says why in its own words`() = harness.attendanceTest {
        periodicEvery(30)
        harness.repository.periodicTapAnswer = { Resource.Error("Jadwal ini tidak meminta tap berkala. (E-170070)") }
        val vm = started()
        val effects = record(vm.effect)

        vm.periodicTap()
        settle()

        assertEquals("Jadwal ini tidak meminta tap berkala. (E-170070)", effects.toasts().last().message)
        assertFalse(vm.uiState.value.isPeriodicSubmitting)
    }

    @Test
    fun `a schedule without an interval asks for nothing and clears any reminder`() = harness.attendanceTest {
        periodicEvery(null)

        val vm = started()

        assertEquals(null, vm.uiState.value.currentPeriod)
        verify { harness.periodicReminderScheduler.cancel() }
        verify(exactly = 0) { harness.periodicReminderScheduler.schedule(any()) }
    }

    @Test
    fun `the day's reminder is planned from the config, in the school's zone and for the reader's group`() =
        harness.attendanceTest {
            periodicEvery(30)
            val plans = mutableListOf<PeriodicReminderPlan>()

            started()

            // Planned again as the day loads (config, then today's record); the last plan stands.
            verify { harness.periodicReminderScheduler.schedule(capture(plans)) }
            val plan = plans.last()
            assertEquals("2026-07-31", plan.date.toString())
            assertEquals("Asia/Makassar", plan.zoneId.id)
            assertEquals(30, plan.schedule.intervalMinutes)
            assertEquals(7 * 60, plan.schedule.startMinute)
            assertEquals(16 * 60, plan.schedule.endMinute)
            assertEquals("slot-1", plan.groupId)
            // The account it was made for, so a reminder outliving a sign-out stays silent.
            assertEquals(USER_ID, plan.userId)
        }

    @Test
    fun `a declared day asks for no tap and clears the reminder`() = harness.attendanceTest {
        periodicEvery(30)
        harness.repository.historyAnswer = {
            Resource.Success(
                listOf(attendanceRecord(outcome = AttendanceOutcome.SICK, statusSource = StatusSource.SELF, checkInAt = null))
            )
        }
        val calls = reminderCalls()

        val vm = started()

        assertNull(vm.uiState.value.currentPeriod)
        assertEquals("cancel", calls.last())
    }

    @Test
    fun `a day checked out of asks for no tap and clears the reminder`() = harness.attendanceTest {
        periodicEvery(
            30,
            state = SlotState.DONE,
            checkInAt = "2026-07-30T23:30:00Z",
            checkOutAt = "2026-07-31T00:55:00Z"
        )
        val calls = reminderCalls()

        val vm = started()

        assertNull(vm.uiState.value.currentPeriod)
        assertEquals("cancel", calls.last())
    }

    @Test
    fun `a schedule that needs no departure keeps asking after the arrival`() = harness.attendanceTest {
        // DONE from the arrival on, with the school day still running.
        periodicEvery(30, state = SlotState.DONE, requiresCheckOut = false, checkInAt = "2026-07-30T23:30:00Z")
        val calls = reminderCalls()

        val vm = started()

        assertEquals(4, vm.uiState.value.currentPeriod?.index)
        assertEquals("schedule", calls.last())
    }

    @Test
    fun `a tap still sending when the screen closes is not abandoned`() = harness.attendanceTest {
        periodicEvery(30)
        val gate = CompletableDeferred<Unit>()
        harness.repository.punchGate = gate
        val answer = harness.repository.periodicTapAnswer
        var answered = false
        harness.repository.periodicTapAnswer = { request -> answered = true; answer(request) }
        val vm = started()

        vm.periodicTap()
        settle()
        vm.viewModelScope.cancel()
        gate.complete(Unit)
        settle()

        assertTrue(answered)
    }
}
