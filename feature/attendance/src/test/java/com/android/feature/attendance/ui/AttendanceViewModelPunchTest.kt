package com.android.feature.attendance.ui

import android.net.Uri
import com.android.core.common.Resource
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.AttendanceViewModelHarness
import com.android.feature.attendance.attendanceTest
import com.android.feature.attendance.CHECK_IN_AT
import com.android.feature.attendance.CHECK_OUT_AT
import com.android.feature.attendance.TODAY
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.attendanceSlot
import com.android.feature.attendance.failedPunch
import com.android.feature.attendance.insideZone
import com.android.feature.attendance.outsideZone
import com.android.feature.attendance.record
import com.android.feature.attendance.settle
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.studentReasons
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.SlotState
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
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
 * `submitPunch` — the fresh fix it judges the punch against, the payload it builds from what
 * survives that, and what it does with each of the three answers the server can give: a punch it
 * recorded, a punch it accepted without recording, and no answer at all.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelPunchTest {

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

    private fun TestScope.started(): AttendanceViewModel = harness.build().also {
        settle()
        it.onLocationPermissionGranted()
        settle()
    }

    private fun List<AttendanceEffect>.toasts() = filterIsInstance<AttendanceEffect.ShowToast>()

    // ---- the zone, judged a second time against the fix actually being sent ----

    /**
     * The gates in performClockIn ran against the fix the screen was already holding. ZoneDetector
     * draws an exact fence, so two consecutive fixes near the boundary genuinely can disagree — and
     * a punch validated inside it that is sent from outside comes back refused with a message that
     * explains nothing.
     */
    @Test
    fun `an arrival whose fresh fix drifted outside the zone is stopped before it is sent`() = harness.attendanceTest {
        harness.locationAnswer = { call -> if (call == 1) insideZone() else outsideZone() }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        val toast = effects.toasts().last()
        assertEquals("Lokasi terbaru ada di luar zona. Pilih status terlebih dahulu.", toast.message)
        assertEquals(ToastType.WARNING, toast.type)
        assertTrue(harness.repository.checkInRequests.isEmpty())
        assertFalse(vm.uiState.value.isSubmitting)
    }

    /** The two gates part company here: an arrival has the reason as its bypass, a departure has nothing. */
    @Test
    fun `a departure whose fresh fix drifted outside the zone is refused in different words`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))
        harness.locationAnswer = { call -> if (call == 1) insideZone() else outsideZone() }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockOut()
        settle()

        assertEquals(
            "Lokasi terbaru ada di luar area sekolah. Presensi pulang harus dilakukan dari dalam area.",
            effects.toasts().last().message
        )
        assertTrue(harness.repository.checkOutRequests.isEmpty())
    }

    /** A declared arrival that is still outside the fence at submit time goes through, reason and all. */
    @Test
    fun `an arrival declared from outside the zone carries its reason and note`() = harness.attendanceTest {
        harness.locationAnswer = { outsideZone() }
        val vm = started()
        vm.onReasonSelected(studentReasons().single { it.code == "SICK" })
        vm.onReasonNoteChanged("demam sejak semalam")
        // Declaring a status makes a photo mandatory, whatever the slot policy says.
        vm.onPhotoCaptured(mockk<Uri>())

        vm.clockIn()
        settle()

        val request = harness.repository.checkInRequests.single()
        assertEquals("SICK", request.reasonCode)
        assertEquals("demam sejak semalam", request.note)
    }

    /**
     * `updateZoneStatus` blanks `reasonNote` the moment a fix lands inside the fence, so the note is
     * captured on the first line of `submitPunch` rather than read after the refetch. A note that
     * took effort to write was disappearing between the tap and the payload.
     */
    @Test
    fun `the note the reader typed survives a fresh fix that lands back inside the zone`() = harness.attendanceTest {
        harness.locationAnswer = { call -> if (call == 1) outsideZone() else insideZone() }
        val vm = started()
        vm.onReasonSelected(studentReasons().single { it.code == "SICK" })
        vm.onReasonNoteChanged("izin ke dokter, sudah kembali")
        vm.onPhotoCaptured(mockk<Uri>())

        vm.clockIn()
        settle()

        val request = harness.repository.checkInRequests.single()
        assertEquals("izin ke dokter, sudah kembali", request.note)
        // The declaration itself is gone with the zone that required it, and that is the point.
        assertNull(request.reasonCode)
    }

    /** The general "Catatan (opsional)" field is the fallback when there is no reason note. */
    @Test
    fun `a punch with no reason note falls back to the memo`() = harness.attendanceTest {
        val vm = started()
        vm.onMemoChanged("titip absen ke wali kelas")

        vm.clockIn()
        settle()

        assertEquals("titip absen ke wali kelas", harness.repository.checkInRequests.single().note)
    }

    @Test
    fun `a punch with nothing written carries no note at all`() = harness.attendanceTest {
        val vm = started()

        vm.clockIn()
        settle()

        assertNull(harness.repository.checkInRequests.single().note)
    }

    /**
     * `/me/check-out` rejects `reasonCode` outright (E-170034), so the payload builder drops it
     * rather than merely hiding the picker: a stale selection surviving into a departure would turn
     * a punch the reader can make into an error they cannot explain.
     */
    @Test
    fun `a reason picked at the arrival gate never reaches a check-out payload`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))
        val vm = started()
        vm.onReasonSelected(studentReasons().single { it.code == "SICK" })
        vm.onReasonNoteChanged("pulang lebih awal")
        vm.onPhotoCaptured(mockk<Uri>())

        vm.clockOut()
        settle()

        val request = harness.repository.checkOutRequests.single()
        assertNull(request.reasonCode)
        // The note is unaffected: a departure may carry one, and it decides nothing server-side.
        assertEquals("pulang lebih awal", request.note)
    }

    // ---- what the punch response writes ----

    /**
     * This is what makes the screen agree with the toast at the moment the toast is sent, instead of
     * one round-trip later — here the refetch that used to be the only writer fails outright, and
     * the confirmed stamp is on screen anyway.
     */
    @Test
    fun `the stamp the server issued is on screen even when the refetch behind it fails`() = harness.attendanceTest {
        harness.repository.configAnswer = { call ->
            if (call == 1) Resource.Success(attendanceConfig())
            else Resource.Error("Masalah koneksi internet")
        }
        val vm = started()

        vm.clockIn()
        settle()

        val state = vm.uiState.value
        assertTrue(state.hasClockedIn)
        assertEquals("09:05", state.clockInTime)
        assertFalse(state.isSubmitting)
    }

    /** The server's own attribution wins over the slot this screen thought it was punching. */
    @Test
    fun `a punch attributed to another slot is followed there rather than written to the wrong one`() = harness.attendanceTest {
        val sent = attendanceSlot(slotId = "slot-1", code = "PAGI")
        val actual = attendanceSlot(slotId = "slot-other", code = "SIANG", state = SlotState.CHECK_IN)
        harness.repository.configAnswer = { call ->
            if (call == 1) Resource.Success(attendanceConfig(slots = listOf(sent)))
            else Resource.Success(attendanceConfig(slots = listOf(sent, actual)))
        }
        harness.repository.checkInAnswer = { Resource.Success(attendanceRecord(slotId = "slot-other")) }
        val vm = started()

        vm.clockIn()
        settle()

        assertEquals("slot-other", vm.uiState.value.activeSlot?.slotId)
        assertEquals("09:05", vm.uiState.value.clockInTime)
    }

    // ---- what the punch is announced as ----

    @Test
    fun `an ordinary arrival is announced with the time the server stamped`() = harness.attendanceTest {
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Berhasil presensi masuk pada 09:05", effects.toasts().first().message)
        assertEquals(ToastType.SUCCESS, effects.toasts().first().type)
    }

    /**
     * A day the server recorded as Izin — exactly what declaring Sakit produces — used to be reported
     * as an ordinary present. The verdict is read off the record the punch returns, never guessed
     * from the reason that was chosen.
     */
    @Test
    fun `a punch the server settled as Izin is named for what it became`() = harness.attendanceTest {
        harness.repository.checkInAnswer = { Resource.Success(attendanceRecord(outcome = AttendanceOutcome.PERMIT)) }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Presensi masuk pada 09:05 tercatat sebagai Izin", effects.toasts().first().message)
    }

    @Test
    fun `a punch the server settled as Alpa is named for that too`() = harness.attendanceTest {
        harness.repository.checkInAnswer = { Resource.Success(attendanceRecord(outcome = AttendanceOutcome.ABSENT)) }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Presensi masuk pada 09:05 tercatat sebagai Alpa", effects.toasts().first().message)
    }

    /**
     * A check-in leaves the day PENDING by definition — the day isn't over — so an ordinary morning
     * is not told it produced a surprising verdict.
     */
    @Test
    fun `an ordinary pending verdict is not named at all`() = harness.attendanceTest {
        harness.repository.checkInAnswer = { Resource.Success(attendanceRecord(outcome = AttendanceOutcome.PENDING)) }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Berhasil presensi masuk pada 09:05", effects.toasts().first().message)
    }

    /**
     * A second check-in is answered in its own words. What the server deliberately does not say is
     * *how* the first arrival was recorded, so neither does this — the phone and the fingerprint
     * machine establish the same presence.
     */
    @Test
    fun `a second arrival is confirmed rather than reported as a fresh one`() = harness.attendanceTest {
        harness.repository.checkInAnswer = { Resource.Success(attendanceRecord(alreadyPresent = true)) }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Kamu sudah tercatat hadir hari ini pada 09:05", effects.toasts().first().message)
    }

    /**
     * The request succeeded and the thing the reader came to do did not happen. Saying "Berhasil"
     * leaves them believing a departure is on file that isn't.
     */
    @Test
    fun `a punch accepted without a stamp is reported as not recorded, and raises no late dialog`() = harness.attendanceTest {
        withSlot(attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT))
        harness.repository.checkOutAnswer = {
            Resource.Success(attendanceRecord(checkOutAt = null, isLate = true, lateMinutes = 20))
        }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockOut()
        settle()

        val toast = effects.toasts().first()
        assertEquals(
            "Server menerima presensi pulang, tapi belum mencatat jamnya. " +
                "Coba muat ulang halaman ini — kalau jamnya tetap kosong, hubungi admin sekolah.",
            toast.message
        )
        assertEquals(ToastType.WARNING, toast.type)
        assertTrue(effects.filterIsInstance<AttendanceEffect.ShowLateWarningDialog>().isEmpty())
    }

    // ---- lateness ----

    /**
     * Two signals sent back to back. The effect channel is `Channel.BUFFERED` precisely so both
     * arrive: on a rendezvous channel `trySend` drops whichever one the collector is not already
     * parked on, and the dialog was simply never appearing.
     */
    @Test
    fun `a late arrival gets both the toast and the dialog, in that order`() = harness.attendanceTest {
        harness.repository.checkInAnswer = {
            Resource.Success(attendanceRecord(isLate = true, lateMinutes = 75))
        }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertEquals("Berhasil presensi masuk pada 09:05", (effects[0] as AttendanceEffect.ShowToast).message)
        assertEquals(75, (effects[1] as AttendanceEffect.ShowLateWarningDialog).lateMinutes)
        assertEquals("Anda terlambat 1 jam 15 menit", vm.uiState.value.lateMessage)
        assertEquals(75, vm.uiState.value.lateMinutes)
    }

    /**
     * The lateness on an `alreadyPresent` record is the morning's, already reported at the time —
     * raising it again would read as a second penalty for tapping twice.
     */
    @Test
    fun `a second arrival raises no late dialog, however late the day already was`() = harness.attendanceTest {
        harness.repository.checkInAnswer = {
            Resource.Success(attendanceRecord(alreadyPresent = true, isLate = true, lateMinutes = 30))
        }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertTrue(effects.filterIsInstance<AttendanceEffect.ShowLateWarningDialog>().isEmpty())
    }

    // ---- the evidence a punch files ----

    /**
     * This photo and note are the only copy of what was just sent — no `/me` payload returns one —
     * so the store owns them from here.
     */
    @Test
    fun `a recorded punch files its evidence for the day the server filed it under`() = harness.attendanceTest {
        val vm = started()
        vm.onMemoChanged("naik motor, sempat hujan")

        vm.clockIn()
        settle()

        val evidence = harness.evidenceStore.getForDate(TODAY).single()
        assertTrue(evidence.isCheckIn)
        assertEquals("slot-1", evidence.slotId)
        assertEquals("naik motor, sempat hujan", evidence.note)
        assertEquals(evidence, vm.uiState.value.checkInEvidence)
    }

    /**
     * An `alreadyPresent` reply wrote nothing and returns before promoting the staged photo, so this
     * punch sent no evidence anywhere. Filing it would overwrite the first arrival's real evidence
     * with a selfie the server never kept.
     */
    @Test
    fun `a punch that wrote nothing files no evidence`() = harness.attendanceTest {
        harness.repository.checkInAnswer = { Resource.Success(attendanceRecord(alreadyPresent = true)) }
        val vm = started()
        vm.onMemoChanged("percobaan kedua")

        vm.clockIn()
        settle()

        assertTrue(harness.evidenceStore.getForDate(TODAY).isEmpty())
    }

    // ---- the failure a landed punch answers ----

    /**
     * A punch that has now actually landed answers the failure that preceded it, so the banner goes
     * with it rather than sitting under a check-in the screen is simultaneously reporting as done.
     * Matched on gate, not on the idempotency key — the successful punch is a new attempt with a new
     * key by definition.
     */
    @Test
    fun `a landed punch clears the refusal that preceded it, and its notification`() = harness.attendanceTest {
        harness.failedPunchStore.add(failedPunch(clientRequestId = "refused-in", isCheckIn = true))
        harness.failedPunchStore.add(failedPunch(clientRequestId = "refused-out", isCheckIn = false))
        val vm = started()
        assertEquals(2, vm.uiState.value.failedPunches.size)

        vm.clockIn()
        settle()

        assertEquals(listOf("refused-out"), harness.failedPunchStore.getAll().map { it.clientRequestId })
        assertEquals(listOf("refused-out"), vm.uiState.value.failedPunches.map { it.clientRequestId })
        verify { harness.punchNotifier.cancel("refused-in") }
    }

    @Test
    fun `dismissing a refusal drops it and takes its notification down`() = harness.attendanceTest {
        harness.failedPunchStore.add(failedPunch(clientRequestId = "refused-in"))
        val vm = started()

        vm.onDismissFailedPunch("refused-in")
        settle()

        assertTrue(harness.failedPunchStore.getAll().isEmpty())
        assertTrue(vm.uiState.value.failedPunches.isEmpty())
        verify { harness.punchNotifier.cancel("refused-in") }
    }

    // ---- the offline queue ----

    /**
     * The queue replays under the same `clientRequestId` the attempt already generated, so a punch
     * the server turns out to have received comes back as itself rather than as a second arrival.
     */
    @Test
    fun `a punch that could not be sent is queued under its own idempotency key and a replay scheduled`() = harness.attendanceTest {
        harness.repository.checkInAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = started()
        vm.onMemoChanged("hujan deras, sinyal hilang")
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        val sent = harness.repository.checkInRequests.single()
        val queued = harness.offlineQueueStore.getAll().single()
        assertEquals(sent.clientRequestId, queued.clientRequestId)
        assertEquals("slot-1", queued.slotId)
        assertTrue(queued.isCheckIn)
        assertEquals("hujan deras, sinyal hilang", queued.note)
        verify { harness.offlineScheduler.scheduleReplay() }

        val toast = effects.toasts().last()
        assertEquals(ToastType.WARNING, toast.type)
        assertEquals(
            "Tidak ada koneksi. Presensi disimpan dan dikirim otomatis saat online — " +
                "kami beri tahu kalau server menolaknya.",
            toast.message
        )
        // Cleared, so the next tap starts from a blank card rather than re-sending this one.
        assertEquals("", vm.uiState.value.memo)
        assertNull(vm.uiState.value.capturedPhotoUri)
        assertFalse(vm.uiState.value.isSubmitting)
    }

    /**
     * A refusal is not a connectivity problem: replaying it would only reproduce the same refusal,
     * so it is reported and dropped rather than queued.
     */
    @Test
    fun `a punch the server refused is not queued`() = harness.attendanceTest {
        harness.repository.checkInAnswer = { Resource.Error("Foto wajib untuk alasan ini. (E-170012)") }
        val vm = started()
        val effects = record(vm.effect)

        vm.clockIn()
        settle()

        assertTrue(harness.offlineQueueStore.getAll().isEmpty())
        verify(exactly = 0) { harness.offlineScheduler.scheduleReplay() }
        val toast = effects.toasts().last()
        assertEquals("Foto wajib untuk alasan ini. (E-170012)", toast.message)
        assertEquals(ToastType.ERROR, toast.type)
    }

    // ---- a departure on top of an arrival ----

    @Test
    fun `a departure keeps the morning's stamp rather than erasing it`() = harness.attendanceTest {
        harness.repository.configAnswer = { call ->
            val slot = attendanceSlot(state = SlotState.CHECK_OUT, checkInAt = CHECK_IN_AT)
            if (call == 1) Resource.Success(attendanceConfig(slots = listOf(slot)))
            else Resource.Success(attendanceConfig(slots = listOf(slot.copy(state = SlotState.DONE))))
        }
        harness.repository.checkOutAnswer = {
            Resource.Success(attendanceRecord(checkInAt = CHECK_IN_AT, checkOutAt = CHECK_OUT_AT))
        }
        val vm = started()

        vm.clockOut()
        settle()

        val state = vm.uiState.value
        assertTrue(state.hasClockedIn)
        assertTrue(state.hasClockedOut)
        assertEquals("09:05", state.clockInTime)
        assertEquals("16:00", state.clockOutTime)
        assertTrue(state.isDayComplete)
    }
}
