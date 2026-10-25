package com.android.feature.attendance.ui.history

import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.ui.AttendanceViewModel
import com.android.feature.attendance.ui.preview.AttendancePreviewData.record
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** How a day of history reads, in the list (Figma "History") and on its page ("History detail"). */
class AttendanceHistoryRowsTest {

    private val zone = "Asia/Makassar"

    @Test
    fun `a punched day reads its span in the school's time`() {
        val row = record(date = "2026-09-21", checkInAt = "2026-09-20T23:14:00Z", checkOutAt = "2026-09-21T07:30:00Z")
            .toRowUi(zone)

        assertEquals("Senin, 21 September", row.title)
        assertEquals("07.14 – 15.30", row.subtitle)
        assertTrue(row.isOpenable)
    }

    @Test
    fun `a late arrival adds how late after the span`() {
        val row = record(checkInAt = "2026-09-17T23:32:00Z", checkOutAt = "2026-09-18T03:30:00Z", lateMinutes = 32)
            .toRowUi(zone)

        assertEquals("07.32 – 11.30 · Telat 32 menit", row.subtitle)
    }

    /** iOS `subtitle(for:)`: a missing time is one en dash, as the day with no punches is. */
    @Test
    fun `a missing time on either side reads a dash`() {
        assertEquals("07.14 – –", record(checkInAt = "2026-09-20T23:14:00Z", checkOutAt = null).toRowUi(zone).subtitle)
        assertEquals("– – 15.30", record(checkInAt = null, checkOutAt = "2026-09-21T07:30:00Z").toRowUi(zone).subtitle)
    }

    @Test
    fun `evidence is a PDF by its key, and only an own filing not yet passed may be withdrawn`() {
        val own = record(AttendanceOutcome.SICK, date = "2026-09-21").copy(statusSource = StatusSource.SELF)

        assertTrue(own.copy(evidenceKey = "core/attendance/ab/surat.PDF").isEvidencePdf)
        assertFalse(own.copy(evidenceKey = "core/attendance/ab/foto.jpg").isEvidencePdf)
        assertTrue(own.isCancellable(today = "2026-09-21"))
        assertFalse(own.isCancellable(today = "2026-09-22"))
        assertFalse(own.copy(statusSource = StatusSource.LETTER).isCancellable(today = "2026-09-20"))
    }

    @Test
    fun `a day without punches reads a dash`() {
        assertEquals("–", record(AttendanceOutcome.SICK).toRowUi(zone).subtitle)
    }

    @Test
    fun `a day still running with nothing on it cannot be opened`() {
        assertFalse(record(AttendanceOutcome.PENDING).toRowUi(zone).isOpenable)
    }

    @Test
    fun `the detail lists each gate with its delta, the day note on the arrival`() {
        val detail = AttendanceHistoryDetailViewModel.detailOf(
            record(
                date = "2026-09-18",
                checkInAt = "2026-09-17T23:32:00Z",
                checkOutAt = "2026-09-18T03:30:00Z",
                lateMinutes = 32,
                note = "Macet di jalan"
            ),
            zone,
            evidence = emptyList()
        )

        assertEquals("Jumat, 18 September 2026", detail.dateLabel)
        assertEquals("07.32", detail.checkIn?.time)
        assertEquals("32 menit", detail.checkIn?.deltaValue)
        assertTrue(detail.checkIn?.isDeltaWarning == true)
        assertEquals("Macet di jalan", detail.checkIn?.note)
        assertEquals("11.30", detail.checkOut?.time)
        assertEquals("0 menit", detail.checkOut?.deltaValue)
        assertFalse(detail.checkOut?.isDeltaWarning == true)
        assertEquals("–", detail.checkOut?.note)
        // No photo on this device for that day: the rows are left out (Figma "no periodic").
        assertNull(detail.checkIn?.photo)
    }

    @Test
    fun `the detail shows the photo the device kept for the day`() {
        val evidence = listOf(AttendancePunchEvidence("2026-09-18", "group-1", true, "/photos/in.jpg", "Pagi", 0L))

        val detail = AttendanceHistoryDetailViewModel.detailOf(
            record(date = "2026-09-18", checkInAt = "2026-09-17T23:32:00Z"),
            zone,
            evidence
        )

        assertEquals("/photos/in.jpg", detail.checkIn?.photo)
        assertEquals("Pagi", detail.checkIn?.note)
    }

    @Test
    fun `a declared day with no punches shows its note instead of empty gates`() {
        val detail = AttendanceHistoryDetailViewModel.detailOf(
            record(AttendanceOutcome.SICK, note = "Demam"),
            zone,
            emptyList()
        )

        assertNull(detail.checkIn)
        assertNull(detail.checkOut)
        assertEquals("Demam", detail.note)
    }

    @Test
    fun `a filing's dates read the way the Leave card writes them`() {
        fun label(from: String, to: String) =
            AttendanceViewModel.leaveRangeLabel(LocalDate.parse(from), LocalDate.parse(to))

        assertEquals("Minggu, 20 September 2026", label("2026-09-20", "2026-09-20"))
        assertEquals("20 – 22 September 2026", label("2026-09-20", "2026-09-22"))
        assertEquals("30 September 2026 – 2 Oktober 2026", label("2026-09-30", "2026-10-02"))
        assertEquals("30 Desember 2026 – 2 Januari 2027", label("2026-12-30", "2027-01-02"))
    }

    @Test
    fun `cancelling a filing takes its run from today, not another status after it`() {
        val records = listOf(
            record(AttendanceOutcome.SICK, date = "2026-09-20", statusSource = StatusSource.SELF),
            record(AttendanceOutcome.SICK, date = "2026-09-21", statusSource = StatusSource.SELF),
            record(AttendanceOutcome.EXCUSED, date = "2026-09-22", statusSource = StatusSource.SELF),
            record(AttendanceOutcome.SICK, date = "2026-09-24", statusSource = StatusSource.SELF)
        )

        assertEquals(listOf("2026-09-20", "2026-09-21"), AttendanceViewModel.ownRunFrom("2026-09-20", records))
    }

    @Test
    fun `a letter's day is not the reader's to cancel`() {
        val records = listOf(
            record(AttendanceOutcome.OFFICIAL_DUTY, date = "2026-09-20", statusSource = StatusSource.LETTER)
        )

        assertTrue(AttendanceViewModel.ownRunFrom("2026-09-20", records).isEmpty())
    }
}
