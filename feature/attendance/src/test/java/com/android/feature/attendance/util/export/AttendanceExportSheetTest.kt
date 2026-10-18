package com.android.feature.attendance.util.export

import com.android.feature.attendance.domain.model.AttendanceExportDay
import com.android.feature.attendance.domain.model.AttendanceExportSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.YearMonth
import java.util.zip.ZipInputStream

/** The download's cells, cell for cell what the web writes for the same rows. */
class AttendanceExportSheetTest {

    private fun day(
        note: String = "",
        status: String = "Hadir",
        checkOutAt: String = "15:30",
        lateMinutes: Int? = 12,
        earlyLeaveMinutes: Int? = null
    ) = AttendanceExportDay(
        name = "Malik", className = "-", nisn = "-", jobTitle = "Guru", gtkNumber = "198001012005011001",
        employmentStatus = "PNS", date = "2026-09-01", status = status, checkInAt = "07:12", checkOutAt = checkOutAt,
        lateMinutes = lateMinutes, earlyLeaveMinutes = earlyLeaveMinutes, note = note
    )

    @Test
    fun `the csv has the web's header, LF between rows, no BOM and none after the last`() {
        val csv = String(AttendanceExportSheet.csv(listOf(day(), day())), Charsets.UTF_8)

        val lines = csv.split("\n")
        assertEquals(
            "Nama,Kelas,NISN,Jabatan,NIP/NIK,Status Kepegawaian,Tanggal,Status,Jam Masuk,Jam Pulang," +
                "Terlambat (menit),Pulang Cepat (menit),Keterangan",
            lines.first()
        )
        assertEquals("Malik,-,-,Guru,198001012005011001,PNS,2026-09-01,Hadir,07:12,15:30,12,,", lines[1])
        assertEquals(3, lines.size)
        assertFalse(csv.startsWith("﻿"))
        assertFalse(csv.endsWith("\n"))
    }

    @Test
    fun `a field is quoted only when it holds a comma, a quote or a line feed`() {
        val csv = String(AttendanceExportSheet.csv(listOf(day(note = "Surat \"ST/041\", dinas\nluar"))), Charsets.UTF_8)

        assertTrue(csv, csv.endsWith(",\"Surat \"\"ST/041\"\", dinas\nluar\""))
    }

    /** `sanitizeCell`: Excel reads these as a formula; the lone dash of a column that does not apply is none. */
    @Test
    fun `a text that would run as a formula gets a leading quote, a lone dash does not`() {
        assertEquals(AttendanceExportSheet.Cell.Text("'=SUM(A1)"), AttendanceExportSheet.text("=SUM(A1)"))
        assertEquals(AttendanceExportSheet.Cell.Text("'-1"), AttendanceExportSheet.text("-1"))
        assertEquals(AttendanceExportSheet.Cell.Text("-"), AttendanceExportSheet.text("-"))
    }

    @Test
    fun `the xlsx is a one-sheet Data package with inline text and numeric minutes`() {
        val entries = unzip(AttendanceExportSheet.xlsx(listOf(day(note = "A & B <ok>"))))

        assertEquals(
            setOf(
                "[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/_rels/workbook.xml.rels",
                "xl/styles.xml", "xl/worksheets/sheet1.xml"
            ),
            entries.keys
        )
        assertTrue(entries.getValue("xl/workbook.xml").contains("<sheet name=\"Data\""))
        val sheet = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("<dimension ref=\"A1:M2\"/>"))
        assertTrue(sheet.contains("<c r=\"K2\"><v>12</v></c>"))
        assertTrue(sheet.contains("<c r=\"E2\" t=\"inlineStr\"><is><t xml:space=\"preserve\">198001012005011001</t></is></c>"))
        assertTrue(sheet.contains("A &amp; B &lt;ok&gt;"))
    }

    @Test
    fun `characters XML cannot carry are dropped rather than breaking the file`() {
        assertEquals("ab\tc", AttendanceExportSheet.escapeXml("a\u0001b\tc￿"))
    }

    @Test
    fun `the file is named after the month asked for, as the web names it`() {
        assertEquals("presensi_saya_2026-09-01_2026-09-30.pdf", AttendanceExportFormat.PDF.fileName(YearMonth.of(2026, 9)))
        assertEquals("presensi_saya_2026-02-01_2026-02-28.csv", AttendanceExportFormat.CSV.fileName(YearMonth.of(2026, 2)))
    }

    // ---- the PDF's text ---------------------------------------------------------------------

    @Test
    fun `a PDF row writes a missing cell as a dash and the date with its weekday`() {
        assertEquals(
            listOf("Selasa, 1 Sep 2026", "Hadir", "07:12", "-", "12", "-", ""),
            AttendanceExportValues.dayCells(day(checkOutAt = "", earlyLeaveMinutes = null))
        )
    }

    @Test
    fun `the percentage takes the Indonesian comma, and nothing obliged prints a dash`() {
        assertEquals("90,91%", AttendanceExportValues.percent(90.91))
        assertEquals("100%", AttendanceExportValues.percent(100.0))
        assertEquals("-", AttendanceExportValues.percent(null))
    }

    @Test
    fun `the totals follow the recap's column order`() {
        val summary = AttendanceExportSummary(
            name = "Malik", present = 20, officialDuty = 1, dispensation = 0, leave = 2, excused = 1, sick = 3,
            absent = 4, obligedDays = 31, lateMinutes = 45, earlyLeaveMinutes = 60, attendancePercent = 64.52
        )

        assertEquals(
            listOf("20", "1", "0", "2", "1", "3", "4", "31", "45", "60", "64,52%"),
            AttendanceExportValues.summaryCells(summary)
        )
    }

    /** 23.30 UTC on the 5th is already the 6th in WITA. */
    @Test
    fun `the signature block is dated in the school's zone`() {
        val printedOn = Instant.parse("2026-10-05T23:30:00Z")

        assertEquals("6 Oktober 2026", AttendanceExportValues.printedOnLabel(printedOn, "Asia/Makassar"))
        assertEquals("1 September 2026", AttendanceExportValues.longDay("2026-09-01"))
    }

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        return entries
    }
}
