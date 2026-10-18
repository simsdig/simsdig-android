package com.android.feature.attendance.util.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.android.feature.attendance.domain.model.AttendanceExportDay
import com.android.feature.attendance.domain.model.AttendanceExportSummary
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The "Rekap Presensi Perorangan" PDF of the caller's month, laid out as the web lays it out
 * (`IndividualDocument` in `src/client/modules/attendance/export/recapPdf.tsx`, `akhmadqasim/core`)
 * and as iOS draws it (`AttendanceExportPDF`): A4 portrait, the school header, the person and the
 * period, one table row per date, the totals, the legend, the head's signature block and "Halaman x
 * dari y" on every page (KB SG-A-12 rules 64 and 65).
 *
 * Drawn with [PdfDocument] and [StaticLayout], so no library is added. The measures are the web's
 * points, and the text is the file's own Indonesian. The system sans-serif stands in for Helvetica,
 * which Android does not ship.
 */
class AttendanceExportPdf(private val export: AttendancePersonalExport, private val printedOn: Instant) {

    fun render(): ByteArray {
        val pages = layout()
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, marks ->
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH.toInt(), PAGE_HEIGHT.toInt(), index + 1).create()
                val page = document.startPage(info)
                val canvas = page.canvas
                marks.forEach { draw(it, canvas) }
                // `PageNumber`: right-aligned, 10pt off the bottom.
                val number = "Halaman ${index + 1} dari ${pages.size}"
                val height = PAGE_NUMBER.measure(number, CONTENT_WIDTH)
                draw(Mark.Text(number, PAGE_NUMBER, RectF(PADDING, PAGE_HEIGHT - PAGE_NUMBER_BOTTOM - height, PADDING + CONTENT_WIDTH, PAGE_HEIGHT - PAGE_NUMBER_BOTTOM)), canvas)
                document.finishPage(page)
            }
            return ByteArrayOutputStream().also { document.writeTo(it) }.toByteArray()
        } finally {
            document.close()
        }
    }

    // ---- Layout -------------------------------------------------------------------------------

    /** Every page's marks, the page numbers aside: those need the page count, known only at the end. */
    private fun layout(): List<List<Mark>> {
        val page = PageCursor()
        header(page)
        identity(page)
        dayTable(page)
        summaryTable(page)
        page.keepTogether(legend())
        page.keepTogether(signature())
        return page.finished()
    }

    /** The school name and address from Pengaturan, then the title, centred. */
    private fun header(page: PageCursor) {
        page.text(export.school.name, SCHOOL_NAME)
        export.school.address?.takeIf { it.isNotBlank() }?.let { address ->
            page.y += ADDRESS_TOP
            page.text(address, SCHOOL_ADDRESS)
        }
        page.y += TITLE_TOP
        page.text("REKAP PRESENSI PERORANGAN", TITLE)
        page.y += HEADER_BOTTOM
    }

    /** "Nama" and "Periode", each label in a 70pt column. */
    private fun identity(page: PageCursor) {
        val valueWidth = CONTENT_WIDTH - IDENTITY_LABEL_WIDTH
        val period = "${AttendanceExportValues.longDay(export.from)} s.d. ${AttendanceExportValues.longDay(export.to)}"
        listOf("Nama" to export.summary.name, "Periode" to period).forEach { (label, value) ->
            val height = maxOf(IDENTITY.measure(label, IDENTITY_LABEL_WIDTH), IDENTITY.measure(": $value", valueWidth))
            page.marks += Mark.Text(label, IDENTITY, RectF(PADDING, page.y, PADDING + IDENTITY_LABEL_WIDTH, page.y + height))
            page.marks += Mark.Text(": $value", IDENTITY, RectF(PADDING + IDENTITY_LABEL_WIDTH, page.y, PADDING + CONTENT_WIDTH, page.y + height))
            page.y += height + IDENTITY_ROW_BOTTOM
        }
        page.y += IDENTITY_BOTTOM
    }

    /**
     * One row per date. A row never splits: one that would cross the bottom moves whole to the next
     * page, where the table opens again with its column heads.
     */
    private fun dayTable(page: PageCursor) {
        val widths = DAY_COLUMNS.map { it.second * DAY_COLUMN_SCALE }
        val head = DAY_COLUMNS.map { it.first }
        page.openTable(head, widths)
        export.days.forEach { day ->
            val cells = AttendanceExportValues.dayCells(day)
            val height = rowHeight(cells, widths, DAY_CELL)
            if (!page.fits(height)) {
                page.closeTable()
                page.newPage()
                page.openTable(head, widths)
            }
            page.row(cells, widths, DAY_CELL, height)
        }
        page.closeTable()
    }

    /** The month's totals in one row under their codes, kept together 8pt under the days. */
    private fun summaryTable(page: PageCursor) {
        val widths = SUMMARY_COLUMNS.map { it.second }
        val head = SUMMARY_COLUMNS.map { it.first }
        val values = AttendanceExportValues.summaryCells(export.summary)
        val headHeight = rowHeight(head, widths, HEAD_CELL)
        val valuesHeight = rowHeight(values, widths, SUMMARY_CELL)
        if (!page.fits(SUMMARY_TOP + RULE + headHeight + valuesHeight)) page.newPage()
        page.y += SUMMARY_TOP
        page.openTable(head, widths)
        page.row(values, widths, SUMMARY_CELL, valuesHeight)
        page.closeTable()
    }

    /** Every status with its code, then what the other columns mean, each line 6pt under the last. */
    private fun legend(): Block = Block().apply {
        AttendanceExportValues.LEGEND_LINES.forEach { line ->
            y += LEGEND_LINE_TOP
            text(line, LEGEND, PADDING, CONTENT_WIDTH)
        }
    }

    /** The printed-on date and "Kepala Sekolah" over a dotted line, in a 200pt column on the right. */
    private fun signature(): Block = Block().apply {
        val x = PADDING + CONTENT_WIDTH - SIGNATURE_WIDTH
        y += SIGNATURE_TOP
        text(AttendanceExportValues.printedOnLabel(printedOn, export.school.timeZone), SIGNATURE, x, SIGNATURE_WIDTH)
        text("Kepala Sekolah", SIGNATURE, x, SIGNATURE_WIDTH)
        y += SIGNATURE_SPACE
        text("(..............................................)", SIGNATURE, x, SIGNATURE_WIDTH)
    }

    // ---- Marks --------------------------------------------------------------------------------

    /** Something placed on a page, in points from the page's top-left corner. */
    private sealed interface Mark {
        data class Fill(val rect: RectF, val gray: Float) : Mark
        data class Text(val text: String, val style: TextStyle, val rect: RectF) : Mark
    }

    private fun draw(mark: Mark, canvas: Canvas) {
        when (mark) {
            is Mark.Fill -> {
                val level = (mark.gray * 255).toInt()
                canvas.drawRect(mark.rect, Paint().apply { color = Color.rgb(level, level, level) })
            }
            is Mark.Text -> {
                if (mark.text.isEmpty()) return
                val layout = mark.style.layout(mark.text, mark.rect.width())
                canvas.save()
                canvas.translate(mark.rect.left, mark.rect.top)
                layout.draw(canvas)
                canvas.restore()
            }
        }
    }

    /** A group of lines that moves to the next page whole (react-pdf's `wrap={false}`). */
    private class Block {
        val lines = mutableListOf<Mark.Text>()
        var y = 0f

        fun text(text: String, style: TextStyle, x: Float, width: Float) {
            val height = style.measure(text, width)
            lines += Mark.Text(text, style, RectF(x, y, x + width, y + height))
            y += height
        }
    }

    /** The page being filled, the pages already full, and where the next mark goes. */
    private class PageCursor {
        private val pages = mutableListOf<List<Mark>>()
        var marks = mutableListOf<Mark>()
        var y = PADDING
        private var tableTop = PADDING

        fun fits(height: Float): Boolean = y + height <= CONTENT_BOTTOM + BREAK_TOLERANCE

        fun newPage() {
            pages += marks
            marks = mutableListOf()
            y = PADDING
        }

        fun finished(): List<List<Mark>> = pages + listOf(marks)

        fun text(text: String, style: TextStyle) {
            val height = style.measure(text, CONTENT_WIDTH)
            marks += Mark.Text(text, style, RectF(PADDING, y, PADDING + CONTENT_WIDTH, y + height))
            y += height
        }

        fun keepTogether(block: Block) {
            if (!fits(block.y)) newPage()
            block.lines.forEach { line ->
                marks += line.copy(rect = RectF(line.rect).apply { offset(0f, y) })
            }
            y += block.y
        }

        /** The table's top rule and its shaded column heads; its left rule waits for [closeTable]. */
        fun openTable(head: List<String>, widths: List<Float>) {
            val width = widths.sum()
            tableTop = y
            marks += Mark.Fill(RectF(PADDING, y, PADDING + width + RULE, y + RULE), 0f)
            y += RULE
            val height = rowHeight(head, widths, HEAD_CELL)
            marks += Mark.Fill(RectF(PADDING + RULE, y, PADDING + RULE + width, y + height), HEAD_FILL)
            row(head, widths, HEAD_CELL, height)
        }

        fun closeTable() {
            marks += Mark.Fill(RectF(PADDING, tableTop, PADDING + RULE, y), 0f)
        }

        /** One row [height] tall: each cell padded 3pt by 2pt, with a 1pt rule on its right and bottom. */
        fun row(cells: List<String>, widths: List<Float>, style: TextStyle, height: Float) {
            var x = PADDING + RULE
            cells.zip(widths).forEach { (text, width) ->
                marks += Mark.Text(
                    text,
                    style,
                    RectF(x + CELL_PADDING_X, y + CELL_PADDING_Y, x + width - CELL_PADDING_X - RULE, y + height - CELL_PADDING_Y - RULE)
                )
                marks += Mark.Fill(RectF(x + width - RULE, y, x + width, y + height), 0f)
                marks += Mark.Fill(RectF(x, y + height - RULE, x + width, y + height), 0f)
                x += width
            }
            y += height
        }
    }

    /** A font size, a weight and an alignment, laid out by [StaticLayout]. */
    private class TextStyle(size: Float, bold: Boolean, private val alignment: Layout.Alignment) {
        private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
            color = Color.BLACK
        }
        private val lineHeight = size * if (bold) 1.19f else 1.156f

        fun layout(text: String, width: Float): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
                .setAlignment(alignment)
                .setIncludePad(false)
                .build()

        fun measure(text: String, width: Float): Float =
            if (text.isEmpty()) lineHeight else maxOf(layout(text, width).height.toFloat(), lineHeight)
    }

    private companion object {
        /** A4 as react-pdf sizes it, with its 24pt padding. */
        const val PAGE_WIDTH = 595.28f
        const val PAGE_HEIGHT = 841.89f
        const val PADDING = 24f
        const val CONTENT_WIDTH = PAGE_WIDTH - PADDING * 2
        const val CONTENT_BOTTOM = PAGE_HEIGHT - PADDING
        const val PAGE_NUMBER_BOTTOM = 10f
        const val BREAK_TOLERANCE = 0.001f

        const val RULE = 1f
        const val CELL_PADDING_X = 2f
        const val CELL_PADDING_Y = 3f
        const val HEAD_FILL = 0xEE / 255f

        // The web's `styles` margins, named after the entry each one comes from.
        const val ADDRESS_TOP = 2f
        const val TITLE_TOP = 8f
        const val HEADER_BOTTOM = 10f
        const val IDENTITY_LABEL_WIDTH = 70f
        const val IDENTITY_ROW_BOTTOM = 2f
        const val IDENTITY_BOTTOM = 8f
        const val SUMMARY_TOP = 8f
        const val LEGEND_LINE_TOP = 6f
        const val SIGNATURE_TOP = 18f
        const val SIGNATURE_WIDTH = 200f
        const val SIGNATURE_SPACE = 42f

        val DAY_COLUMNS = listOf(
            "Tanggal" to 118f, "Status" to 70f, "Masuk" to 44f, "Pulang" to 44f,
            "Terlambat" to 50f, "Pulang Cepat" to 56f, "Keterangan" to 165f
        )

        /** The status codes in the order the recap prints them, then the totals (`SUMMARY_COLUMNS`). */
        val SUMMARY_COLUMNS = listOf("H", "DL", "DP", "C", "I", "S", "A").map { it to 22f } +
            listOf("HW" to 26f, "Terlambat" to 50f, "Pulang Cepat" to 50f, "% Hadir" to 42f)

        /**
         * The day columns add up to 547pt, but a row has only the content width less the table's left
         * rule, so flexbox shrinks every column by its share.
         */
        val DAY_COLUMN_SCALE = (CONTENT_WIDTH - RULE) / DAY_COLUMNS.sumOf { it.second.toDouble() }.toFloat()

        val SCHOOL_NAME = TextStyle(12f, bold = true, Layout.Alignment.ALIGN_CENTER)
        val SCHOOL_ADDRESS = TextStyle(8f, bold = false, Layout.Alignment.ALIGN_CENTER)
        val TITLE = TextStyle(10f, bold = true, Layout.Alignment.ALIGN_CENTER)
        val IDENTITY = TextStyle(9f, bold = false, Layout.Alignment.ALIGN_NORMAL)
        val HEAD_CELL = TextStyle(6.5f, bold = true, Layout.Alignment.ALIGN_CENTER)
        val DAY_CELL = TextStyle(7f, bold = false, Layout.Alignment.ALIGN_NORMAL)
        val SUMMARY_CELL = TextStyle(6.5f, bold = false, Layout.Alignment.ALIGN_CENTER)
        val LEGEND = TextStyle(7f, bold = false, Layout.Alignment.ALIGN_NORMAL)
        val SIGNATURE = TextStyle(8f, bold = false, Layout.Alignment.ALIGN_CENTER)
        val PAGE_NUMBER = TextStyle(7f, bold = false, Layout.Alignment.ALIGN_OPPOSITE)

        fun rowHeight(cells: List<String>, widths: List<Float>, style: TextStyle): Float =
            cells.zip(widths).maxOfOrNull { (text, width) ->
                style.measure(text, width - CELL_PADDING_X * 2 - RULE)
            }?.let { it + CELL_PADDING_Y * 2 + RULE } ?: 0f
    }
}

/** The text the PDF prints, apart from how it is drawn, so it can be checked without a canvas. */
internal object AttendanceExportValues {

    private val ID = Locale("id", "ID")

    /** "Kamis, 1 Okt 2026". */
    private val DAY = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", ID)

    /** "1 Oktober 2026". */
    private val LONG_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", ID)

    val LEGEND_LINES = listOf(
        "Keterangan:",
        "H = Hadir  ·  DL = Dinas Luar  ·  DP = Dispensasi  ·  C = Cuti  ·  I = Izin  ·  S = Sakit  ·  A = Alfa",
        "HW = hari wajib presensi  ·  Terlambat dan Pulang Cepat dalam menit  ·  % Hadir = hari Hadir dibagi hari wajib"
    )

    fun dayCells(day: AttendanceExportDay): List<String> = listOf(
        runCatching { LocalDate.parse(day.date).format(DAY) }.getOrDefault(day.date),
        orDash(day.status),
        orDash(day.checkInAt),
        orDash(day.checkOutAt),
        day.lateMinutes?.toString() ?: "-",
        day.earlyLeaveMinutes?.toString() ?: "-",
        day.note
    )

    fun summaryCells(summary: AttendanceExportSummary): List<String> =
        listOf(
            summary.present, summary.officialDuty, summary.dispensation, summary.leave, summary.excused,
            summary.sick, summary.absent, summary.obligedDays, summary.lateMinutes, summary.earlyLeaveMinutes
        ).map(Int::toString) + percent(summary.attendancePercent)

    /** An ISO day as "1 Oktober 2026". */
    fun longDay(isoDay: String): String = runCatching { LocalDate.parse(isoDay).format(LONG_DATE) }.getOrDefault(isoDay)

    /**
     * The signature block's date in the school's zone. A zone this device does not know falls back
     * to its own, rather than to UTC, which would date the block a day early every morning in WITA.
     */
    fun printedOnLabel(printedOn: Instant, timeZone: String): String {
        val zone = runCatching { ZoneId.of(timeZone) }.getOrDefault(ZoneId.systemDefault())
        return printedOn.atZone(zone).format(LONG_DATE)
    }

    /** `formatPercent`: up to two decimals with the Indonesian comma, or `-` when nothing was obliged. */
    fun percent(value: Double?): String {
        if (value == null) return "-"
        val format = NumberFormat.getNumberInstance(ID).apply { maximumFractionDigits = 2 }
        return format.format(value) + "%"
    }

    private fun orDash(value: String): String = value.ifEmpty { "-" }
}
