package com.android.feature.attendance.ui

import com.android.feature.attendance.data.local.AttendanceFailedPunch
import com.android.feature.attendance.ui.components.StatusTone
import com.android.feature.attendance.ui.preview.AttendancePreviewData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What the Presensi screen says about taps that have not reached the server (KB SG-A-12 rules 106 and 107):
 * the banner while one is queued or the screen is offline, and the notice once a queued tap was refused.
 */
class AttendanceOfflineNoticeTest {

    private fun banner(state: AttendanceUiState): BannerUi? = AttendancePresenter.present(state).banner

    @Test
    fun `Offline (banner) - drawn from the saved copy, the screen says so and when it was saved`() {
        val banner = banner(AttendancePreviewData.offlineSaved)

        assertEquals(StatusTone.INFO, banner?.tone)
        assertEquals("Kamu sedang offline", banner?.title)
        assertEquals(
            "Data dari pembaruan terakhir pukul 07.05. Presensi tetap bisa dilakukan dan dikirim otomatis saat koneksi kembali.",
            banner?.body
        )
    }

    @Test
    fun `Offline (check-out queued) - a queued departure warns with the time the check-out window closes`() {
        val banner = banner(AttendancePreviewData.offlineCheckOutQueued)

        assertEquals(StatusTone.WARNING, banner?.tone)
        assertEquals("Presensi pulang belum terkirim", banner?.title)
        assertEquals(
            "Sambungkan internet sebelum pukul 18.00. Setelah waktu presensi pulang ditutup, presensi ini tidak bisa tercatat lagi.",
            banner?.body
        )
    }

    @Test
    fun `a queued tap outranks being offline`() {
        val state = AttendancePreviewData.offline.copy(savedDataTime = "07.05")

        assertEquals("Presensi masuk belum terkirim", banner(state)?.title)
    }

    @Test
    fun `both taps queued are named together`() {
        val state = AttendancePreviewData.offline.copy(queuedCheckOut = QueuedPunchUi("15.05", null, null))

        assertEquals("Presensi masuk dan pulang belum terkirim", banner(state)?.title)
    }

    @Test
    fun `without a check-out the day ends when the check-in window closes`() {
        val state = AttendancePreviewData.offline.let { offline ->
            offline.copy(activeSlot = offline.activeSlot?.copy(requiresCheckOut = false), nowSecondOfDay = 9 * 3600)
        }

        assertEquals(
            "Sambungkan internet sebelum pukul 10.00. Setelah waktu presensi masuk ditutup, presensi ini tidak bisa tercatat lagi.",
            banner(state)?.body
        )
    }

    @Test
    fun `a check-out window with no close falls back to the check-in close and names that window`() {
        val state = AttendancePreviewData.offlineCheckOutQueued.let { queued ->
            val slot = queued.activeSlot!!
            queued.copy(activeSlot = slot.copy(window = slot.window.copy(checkOutCloseAt = null)), nowSecondOfDay = 9 * 3600)
        }

        assertEquals(
            "Sambungkan internet sebelum pukul 10.00. Setelah waktu presensi masuk ditutup, presensi ini tidak bisa tercatat lagi.",
            banner(state)?.body
        )
    }

    @Test
    fun `once the day has ended the banner stops naming a deadline that has passed`() {
        val state = AttendancePreviewData.offlineCheckOutQueued.copy(nowSecondOfDay = 18 * 3600 + 30 * 60)

        assertEquals(
            "Waktu presensi pulang sudah ditutup pukul 18.00, jadi presensi ini kemungkinan tidak tercatat. " +
                "Presensi tetap dikirim saat koneksi kembali.",
            banner(state)?.body
        )
    }

    @Test
    fun `the refusal waits for the school's time zone before it is shown`() {
        val state = AttendancePreviewData.loading.copy(failedPunches = listOf(refused("Hari presensi sudah berakhir.")))

        assertNull(state.refusedNotice)
    }

    @Test
    fun `online with nothing queued there is no banner`() {
        assertNull(banner(AttendancePreviewData.checkedIn))
    }

    @Test
    fun `no banner over the loading skeleton`() {
        assertNull(banner(AttendancePreviewData.loading.copy(savedDataTime = "07.05")))
    }

    private fun refused(message: String?, occurredAt: Long = TAPPED_AT) = AttendanceFailedPunch(
        clientRequestId = "queued-1",
        slotId = "slot-1",
        isCheckIn = false,
        note = null,
        photoFilePath = null,
        message = message,
        queuedAtEpochMillis = QUEUED_AT,
        failedAtEpochMillis = QUEUED_AT + 60_000L,
        occurredAtEpochMillis = occurredAt
    )

    @Test
    fun `Offline (refused, day ended) - the notice names the tap, its day and time, and the server's reason`() {
        val notice = AttendancePresenter.refusedNotice(refused("Hari presensi sudah berakhir. (E-170080)"), "Asia/Makassar")

        assertEquals("Presensi Pulang Tidak Tercatat", notice.title)
        assertEquals(
            "Presensi pulang Senin, 21 September pukul 15.05 yang tersimpan saat offline ditolak server. " +
                "Alasan: Hari presensi sudah berakhir. (E-170080).",
            notice.body
        )
    }

    @Test
    fun `a refusal saved without a reason or a tap time still reads whole`() {
        val notice = AttendancePresenter.refusedNotice(refused(message = null, occurredAt = 0L), "Asia/Makassar")

        assertEquals("Presensi pulang Senin, 21 September pukul 15.10 yang tersimpan saat offline ditolak server.", notice.body)
    }

    private companion object {
        /** 15:05 WITA on Monday 21 September 2026. */
        const val TAPPED_AT = 1_789_974_300_000L

        /** Five minutes later, when the tap was queued. */
        const val QUEUED_AT = TAPPED_AT + 5 * 60_000L
    }
}
