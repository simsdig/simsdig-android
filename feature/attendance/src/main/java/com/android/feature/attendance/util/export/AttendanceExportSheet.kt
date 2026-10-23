package com.android.feature.attendance.util.export

import com.android.feature.attendance.domain.model.AttendanceExportDay
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object AttendanceExportSheet {

    internal sealed interface Cell {
        data class Text(val value: String) : Cell
        data class Number(val value: Int) : Cell
    }

    val HEADERS = listOf(
        "Nama", "Kelas", "NISN", "Jabatan", "NIP/NIK", "Status Kepegawaian", "Tanggal", "Status",
        "Jam Masuk", "Jam Pulang", "Terlambat (menit)", "Pulang Cepat (menit)", "Keterangan"
    )

    internal fun cells(day: AttendanceExportDay): List<Cell> = listOf(
        text(day.name), text(day.className), text(day.nisn), text(day.jobTitle), text(day.gtkNumber),
        text(day.employmentStatus), text(day.date), text(day.status), text(day.checkInAt),
        text(day.checkOutAt), number(day.lateMinutes), number(day.earlyLeaveMinutes), text(day.note)
    )

    fun csv(days: List<AttendanceExportDay>): ByteArray {
        val header = HEADERS.joinToString(",") { csvField(Cell.Text(it)) }
        val rows = days.map { day -> cells(day).joinToString(",") { csvField(it) } }
        return (listOf(header) + rows).joinToString("\n").toByteArray(Charsets.UTF_8)
    }

    private fun csvField(cell: Cell): String = when (cell) {
        is Cell.Number -> cell.value.toString()
        is Cell.Text -> {
            val value = cell.value
            if (value.any { it == ',' || it == '"' || it == '\n' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
        }
    }

    fun xlsx(days: List<AttendanceExportDay>): ByteArray {
        val rows = listOf(HEADERS.map { Cell.Text(it) }) + days.map(::cells)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            listOf(
                "[Content_Types].xml" to CONTENT_TYPES,
                "_rels/.rels" to ROOT_RELATIONSHIPS,
                "xl/workbook.xml" to WORKBOOK,
                "xl/_rels/workbook.xml.rels" to WORKBOOK_RELATIONSHIPS,
                "xl/styles.xml" to STYLES,
                "xl/worksheets/sheet1.xml" to worksheet(rows)
            ).forEach { (path, xml) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun worksheet(rows: List<List<Cell>>): String {
        val lastCell = columnName(HEADERS.size - 1) + rows.size
        val xml = StringBuilder(XML_DECLARATION)
            .append("<worksheet xmlns=\"$SPREADSHEET_NS\"><dimension ref=\"A1:$lastCell\"/><sheetData>")
        rows.forEachIndexed { rowIndex, row ->
            val number = rowIndex + 1
            xml.append("<row r=\"$number\">")
            row.forEachIndexed { column, cell ->
                val reference = columnName(column) + number
                when (cell) {
                    is Cell.Number -> xml.append("<c r=\"$reference\"><v>${cell.value}</v></c>")
                    is Cell.Text -> xml.append("<c r=\"$reference\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                        .append(escapeXml(cell.value))
                        .append("</t></is></c>")
                }
            }
            xml.append("</row>")
        }
        return xml.append("</sheetData></worksheet>").toString()
    }

    private fun columnName(index: Int): String = ('A' + index).toString()

    /** Escapes markup and drops chars XML 1.0 cannot carry, which would make Excel refuse the file. */
    internal fun escapeXml(text: String): String = buildString {
        for (char in text) {
            when {
                char == '&' -> append("&amp;")
                char == '<' -> append("&lt;")
                char == '>' -> append("&gt;")
                char == '\t' || char == '\n' || char == '\r' -> append(char)
                char.code < 0x20 || char == '￾' || char == '￿' -> Unit
                else -> append(char)
            }
        }
    }

    internal fun text(value: String): Cell =
        if (value.length > 1 && value.first() in FORMULA_STARTS) Cell.Text("'$value") else Cell.Text(value)

    private fun number(minutes: Int?): Cell = minutes?.let { Cell.Number(it) } ?: Cell.Text("")

    private const val FORMULA_STARTS = "=+-@\t\r"

    private const val XML_DECLARATION = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
    private const val SPREADSHEET_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val RELATIONSHIP_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PACKAGE_RELATIONSHIP_NS = "http://schemas.openxmlformats.org/package/2006/relationships"

    private const val CONTENT_TYPES = XML_DECLARATION +
        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/xl/workbook.xml\" " +
        "ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
        "<Override PartName=\"/xl/worksheets/sheet1.xml\" " +
        "ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
        "<Override PartName=\"/xl/styles.xml\" " +
        "ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
        "</Types>"

    private const val ROOT_RELATIONSHIPS = XML_DECLARATION +
        "<Relationships xmlns=\"$PACKAGE_RELATIONSHIP_NS\">" +
        "<Relationship Id=\"rId1\" Type=\"$RELATIONSHIP_NS/officeDocument\" Target=\"xl/workbook.xml\"/>" +
        "</Relationships>"

    private const val WORKBOOK = XML_DECLARATION +
        "<workbook xmlns=\"$SPREADSHEET_NS\" xmlns:r=\"$RELATIONSHIP_NS\">" +
        "<sheets><sheet name=\"Data\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
        "</workbook>"

    private const val WORKBOOK_RELATIONSHIPS = XML_DECLARATION +
        "<Relationships xmlns=\"$PACKAGE_RELATIONSHIP_NS\">" +
        "<Relationship Id=\"rId1\" Type=\"$RELATIONSHIP_NS/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
        "<Relationship Id=\"rId2\" Type=\"$RELATIONSHIP_NS/styles\" Target=\"styles.xml\"/>" +
        "</Relationships>"

    private const val STYLES = XML_DECLARATION +
        "<styleSheet xmlns=\"$SPREADSHEET_NS\">" +
        "<fonts count=\"1\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
        "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill></fills>" +
        "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
        "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
        "<cellXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/></cellXfs>" +
        "</styleSheet>"
}
