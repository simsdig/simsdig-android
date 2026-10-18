package com.android.feature.attendance.ui

import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.ui.components.MarkerStyle
import com.android.feature.attendance.ui.components.StatusTone
import com.android.feature.attendance.ui.components.TimeTone
import com.android.feature.attendance.ui.preview.AttendancePreviewData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which Figma state the Presensi screen is in, for each day the app can be handed. Each test names
 * the frame it pins; the preview of that frame is built from the same [AttendancePreviewData].
 */
class AttendancePresenterTest {

    private fun punch(state: AttendanceUiState): AttendanceBody.Punch =
        AttendancePresenter.present(state).body as AttendanceBody.Punch

    @Test
    fun `Default - the arrival is next and the button checks in`() {
        val body = punch(AttendancePreviewData.default)

        assertEquals(MarkerStyle.ACTIVE, body.timeline[0].marker)
        assertEquals(MarkerStyle.PENDING, body.timeline[1].marker)
        assertEquals(TimeTone.EMPTY, body.timeline[0].timeTone)
        assertEquals(ActionUi("Masuk", ActionIntent.CHECK_IN, enabled = true, offersReport = true), body.action)
        assertTrue(body.showNote)
    }

    @Test
    fun `Checked in - the arrival greys with its time, note and photo, the departure is next`() {
        val body = punch(AttendancePreviewData.checkedIn)

        val masuk = body.timeline[0]
        assertEquals(MarkerStyle.DONE, masuk.marker)
        assertEquals("07.14", masuk.time)
        assertEquals(TimeTone.RECORDED, masuk.timeTone)
        assertEquals("Macet di Jl. M.T. Haryono", masuk.note)
        assertEquals("preview.jpg", masuk.photo)
        assertEquals(MarkerStyle.ACTIVE, body.timeline[1].marker)
        assertEquals(ActionUi("Pulang", ActionIntent.CHECK_OUT, enabled = true), body.action)
    }

    @Test
    fun `Done - both gates grey, no note, Selesai is off`() {
        val body = punch(AttendancePreviewData.done)

        assertTrue(body.timeline.all { it.marker == MarkerStyle.DONE })
        assertFalse(body.showNote)
        assertEquals("Selesai", body.action.label)
        assertFalse(body.action.enabled)
    }

    @Test
    fun `Done (late) - an early departure is flagged on its row and its time`() {
        val pulang = punch(AttendancePreviewData.doneEarly).timeline[1]

        assertEquals("Pulang cepat 1 jam 51 menit", pulang.flag)
        assertEquals(TimeTone.FLAGGED, pulang.timeTone)
        assertEquals("13.39", pulang.time)
    }

    @Test
    fun `Periodic tap - the card says when the next one is due and the button confirms presence`() {
        val body = punch(AttendancePreviewData.periodic)

        assertEquals("berikutnya 09.00", body.periodic?.subtitle)
        assertEquals(ActionIntent.PERIODIC_TAP, body.action.intent)
        assertEquals("Konfirmasi Hadir", body.action.label)
    }

    @Test
    fun `no periodic card on a schedule that asks for none`() {
        assertNull(punch(AttendancePreviewData.checkedIn).periodic)
    }

    @Test
    fun `Loading - the skeleton until the config and a location have landed`() {
        assertEquals(AttendanceBody.Loading, AttendancePresenter.present(AttendancePreviewData.loading).body)
        assertEquals(AttendanceBody.Loading, AttendancePresenter.present(AttendancePreviewData.loadFailed).body)
    }

    @Test
    fun `Not open yet - the button is off and says when check-in opens`() {
        val action = punch(AttendancePreviewData.notOpenYet).action

        assertFalse(action.enabled)
        assertEquals("Masuk", action.label)
        assertEquals("Presensi masuk dibuka pukul 06.00.", action.helper)
    }

    @Test
    fun `Between windows - arrived, and the departure has not opened`() {
        val body = punch(AttendancePreviewData.betweenWindows)

        assertEquals(MarkerStyle.DONE, body.timeline[0].marker)
        assertEquals(MarkerStyle.ACTIVE, body.timeline[1].marker)
        assertFalse(body.action.enabled)
        assertEquals("Pulang", body.action.label)
        assertEquals("Presensi pulang dibuka pukul 14.00.", body.action.helper)
    }

    @Test
    fun `Missed check-in - the arrival greys empty and the departure can still be punched`() {
        val body = punch(AttendancePreviewData.missedCheckIn)

        assertEquals(MarkerStyle.DONE, body.timeline[0].marker)
        assertEquals(TimeTone.EMPTY, body.timeline[0].timeTone)
        assertEquals(
            ActionUi(
                "Pulang",
                ActionIntent.CHECK_OUT,
                enabled = true,
                helper = "Kamu belum melakukan presensi masuk hari ini. Kepulangan tetap tercatat, " +
                    "tetapi hari ini tersimpan tanpa jam masuk.",
                offersReport = true
            ),
            body.action
        )
    }

    /** A school that settles a missed check-in through the departure alone (SG-217). */
    private fun AttendanceUiState.departureWithoutArrival(): AttendanceUiState =
        copy(config = config?.copy(allowCheckOutWithoutCheckIn = true))

    @Test
    fun `missed check-in before the departure opens - Pulang says when it opens, not Masuk`() {
        // Core sends NOT_OPEN for the departure leg here: no arrival, check-in closed at 10.00.
        val body = punch(
            AttendancePreviewData.state(AttendancePreviewData.slot(SlotState.NOT_OPEN), clock = "11:57")
                .departureWithoutArrival()
        )

        assertEquals(MarkerStyle.DONE, body.timeline[0].marker)
        assertEquals(TimeTone.EMPTY, body.timeline[0].timeTone)
        assertEquals(MarkerStyle.ACTIVE, body.timeline[1].marker)
        assertEquals(
            ActionUi("Pulang", ActionIntent.CHECK_OUT, enabled = false, helper = "Presensi pulang dibuka pukul 14.00.", offersReport = true),
            body.action
        )
    }

    @Test
    fun `before check-in opens, a school that allows a departure alone still offers Masuk`() {
        val action = punch(AttendancePreviewData.notOpenYet.departureWithoutArrival()).action

        assertEquals("Masuk", action.label)
        assertEquals("Presensi masuk dibuka pukul 06.00.", action.helper)
    }

    @Test
    fun `missed check-in after the departure closed - Pulang says it is closed`() {
        val action = punch(
            AttendancePreviewData.state(AttendancePreviewData.slot(SlotState.CLOSED), clock = "19:00")
                .departureWithoutArrival()
        ).action

        assertEquals(
            ActionUi("Pulang", ActionIntent.CHECK_OUT, enabled = false, helper = "Waktu presensi sudah lewat.", offersReport = true),
            action
        )
    }

    @Test
    fun `a school that needs the arrival first keeps Masuk closed once check-in has closed`() {
        val action = punch(AttendancePreviewData.state(AttendancePreviewData.slot(SlotState.CLOSED), clock = "11:57")).action

        assertEquals(
            ActionUi("Masuk", ActionIntent.CHECK_IN, enabled = false, helper = "Waktu presensi sudah lewat.", offersReport = true),
            action
        )
    }

    @Test
    fun `Outside zone - someone who has not arrived is offered Tidak Bisa Hadir in place of the punch`() {
        val action = punch(AttendancePreviewData.outsideZone).action

        assertEquals(
            ActionUi(
                "Tidak Bisa Hadir",
                ActionIntent.REPORT_ABSENCE,
                enabled = true,
                helper = "Kamu di luar area sekolah. Laporkan kalau tidak bisa hadir hari ini.",
                isReport = true
            ),
            action
        )
    }

    /** iOS `offersReportAsPrimary`: only a check-in due stands the report in for the punch. */
    @Test
    fun `outside the zone with only the departure open, the report stays under a closed Pulang`() {
        val state = AttendancePreviewData.missedCheckIn.copy(isUserInsideZone = false)

        val action = punch(state).action

        assertEquals("Pulang", action.label)
        assertFalse(action.isReport)
        assertFalse(action.enabled)
        assertTrue(action.offersReport)
        assertEquals("Presensi ini hanya bisa dilakukan di area sekolah.", action.helper)
    }

    @Test
    fun `an arrival settles today, so the report is no longer offered`() {
        assertFalse(punch(AttendancePreviewData.checkedIn).action.offersReport)
        assertFalse(punch(AttendancePreviewData.offline).action.offersReport)
    }

    @Test
    fun `a queued arrival says it goes when the connection is back`() {
        assertEquals(
            "Presensi tersimpan di perangkat dan akan dikirim saat koneksi kembali.",
            punch(AttendancePreviewData.offline).action.helper
        )
    }

    @Test
    fun `a queued departure settles the day as Selesai, with the queued footnote`() {
        val state = AttendancePreviewData.checkedIn.copy(queuedCheckOut = QueuedPunchUi("15.30", null, null))

        val body = punch(state)

        assertEquals(
            ActionUi(
                "Selesai",
                ActionIntent.NONE,
                enabled = false,
                helper = "Presensi tersimpan di perangkat dan akan dikirim saat koneksi kembali."
            ),
            body.action
        )
        assertFalse(body.showNote)
    }

    @Test
    fun `the note is only offered while a gate is open`() {
        assertFalse(punch(AttendancePreviewData.notOpenYet).showNote)
        assertTrue(punch(AttendancePreviewData.checkedIn).showNote)
    }

    @Test
    fun `the Jadwal action is off when neither today nor the saved week has a schedule`() {
        assertFalse(AttendancePresenter.present(AttendancePreviewData.state(slot = null)).hasSchedule)
        assertTrue(AttendancePresenter.present(AttendancePreviewData.default).hasSchedule)
    }

    @Test
    fun `outside the zone after arriving, the departure is off and says where to punch from`() {
        val state = AttendancePreviewData.checkedIn.copy(isUserInsideZone = false)

        val action = punch(state).action

        assertEquals(ActionIntent.CHECK_OUT, action.intent)
        assertFalse(action.enabled)
        assertEquals("Presensi ini hanya bisa dilakukan di area sekolah.", action.helper)
    }

    @Test
    fun `a reader who may file nothing is not offered Tidak bisa hadir`() {
        val state = AttendancePreviewData.outsideZone.let {
            it.copy(config = it.config?.copy(submittableStatuses = emptyList()))
        }

        val action = punch(state).action

        assertEquals("Masuk", action.label)
        assertFalse(action.enabled)
    }

    @Test
    fun `a missing location permission asks for it from the button`() {
        val action = punch(AttendancePreviewData.locationMissing).action

        assertEquals(ActionIntent.REQUEST_LOCATION, action.intent)
        assertTrue(action.enabled)
    }

    @Test
    fun `a location that failed to load offers to load it again`() {
        val state = AttendancePreviewData.default.copy(
            locationState = LocationFetchState.Error,
            locationErrorMessage = "Tidak dapat mengambil lokasi."
        )

        val action = punch(state).action

        assertEquals(ActionIntent.RETRY_LOCATION, action.intent)
        assertEquals("Tidak dapat mengambil lokasi.", action.helper)
    }

    @Test
    fun `a punch in flight holds the button`() {
        assertFalse(punch(AttendancePreviewData.default.copy(isSubmitting = true)).action.enabled)
    }

    @Test
    fun `Offline (queued) - the queued arrival shows greyed with its time and the departure is next`() {
        val body = punch(AttendancePreviewData.offline)

        val masuk = body.timeline[0]
        assertEquals(TimeTone.QUEUED, masuk.timeTone)
        assertEquals("07.14", masuk.time)
        assertEquals(MarkerStyle.DONE, masuk.marker)
        assertEquals(MarkerStyle.ACTIVE, body.timeline[1].marker)
        assertEquals("Pulang", body.action.label)
    }

    @Test
    fun `Holiday - the day off is named, with no punch flow`() {
        val body = AttendancePresenter.present(AttendancePreviewData.holiday).body

        assertEquals(AttendanceBody.DayOff("Libur", "Hari Kemerdekaan RI"), body)
    }

    @Test
    fun `a day with no schedule says so rather than showing a dead button`() {
        val state = AttendancePreviewData.state(slot = null)

        assertEquals(
            AttendanceBody.DayOff("Tidak ada presensi", "Tidak ada jadwal presensi hari ini."),
            AttendancePresenter.present(state).body
        )
    }

    @Test
    fun `Leave - a declared day shows its card instead of the punch flow`() {
        val body = AttendancePresenter.present(AttendancePreviewData.leave).body as AttendanceBody.Leave

        assertEquals("Izin", body.leave.status)
        assertTrue(body.leave.canCancel)
    }

    @Test
    fun `Leave (from letter) - a letter's day names the letter and cannot be cancelled`() {
        val body = AttendancePresenter.present(AttendancePreviewData.leaveFromLetter).body as AttendanceBody.Leave

        assertEquals("ST/041/IX/2026", body.leave.letterNumber)
        assertFalse(body.leave.canCancel)
    }

    @Test
    fun `a schedule with no departure has one gate`() {
        val slot = AttendancePreviewData.slot(SlotState.CHECK_IN).copy(requiresCheckOut = false)

        assertEquals(1, punch(AttendancePreviewData.state(slot)).timeline.size)
    }

    @Test
    fun `a late arrival is flagged on its row`() {
        val state = AttendancePreviewData.checkedIn.copy(todayRecord = AttendancePreviewData.record(lateMinutes = 32))

        assertEquals("Terlambat 32 menit", punch(state).timeline[0].flag)
    }

    @Test
    fun `durations read in hours and minutes`() {
        assertEquals("32 menit", AttendancePresenter.durationLabel(32))
        assertEquals("2 jam", AttendancePresenter.durationLabel(120))
        assertEquals("1 jam 51 menit", AttendancePresenter.durationLabel(111))
    }

    @Test
    fun `every status has the badge tone the design gives it`() {
        assertEquals(StatusTone.SUCCESS, AttendanceOutcome.PRESENT.badge().tone)
        assertEquals(StatusTone.WARNING, AttendanceOutcome.SICK.badge().tone)
        assertEquals(StatusTone.ERROR, AttendanceOutcome.ABSENT.badge().tone)
        assertEquals(StatusTone.NEUTRAL, AttendanceOutcome.PENDING.badge().tone)
        listOf(
            AttendanceOutcome.EXCUSED,
            AttendanceOutcome.OFFICIAL_DUTY,
            AttendanceOutcome.LEAVE,
            AttendanceOutcome.DISPENSATION
        ).forEach { assertEquals(StatusTone.INFO, it.badge().tone) }
    }
}
