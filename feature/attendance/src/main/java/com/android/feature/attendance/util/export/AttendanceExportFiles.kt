package com.android.feature.attendance.util.export

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.core.content.FileProvider
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import java.io.File
import java.time.Instant
import java.time.YearMonth

/** The three files the history's download menu offers (Figma "History (download)"), in its order. */
enum class AttendanceExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    @DrawableRes val icon: Int
) {
    PDF("PDF", "pdf", "application/pdf", R.drawable.ic_ph_file_pdf),
    XLSX("Excel", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", R.drawable.ic_ph_file_xls),
    CSV("CSV", "csv", "text/csv", R.drawable.ic_ph_file_csv);

    /**
     * The web's name for the same file, `presensi_saya_<from>_<to>`, from the month asked for rather
     * than from the answer, so nothing the server sends ends up in a path.
     */
    fun fileName(month: YearMonth): String = "presensi_saya_${month.atDay(1)}_${month.atEndOfMonth()}.$extension"
}

/** Lays a month out as a file on the phone. Swapped in tests, which have no PdfDocument or cache folder. */
fun interface AttendanceExportWriter {
    /** Blocking work: called off the main thread. */
    fun write(format: AttendanceExportFormat, month: YearMonth, export: AttendancePersonalExport): File
}

/**
 * Writes the file into the cache folder `:app`'s FileProvider already shares (`file_paths.xml` maps
 * the whole of it), replacing the last download of the same name, so the folder never holds more
 * than one copy of each month and format.
 */
class AttendanceExportFileWriter(private val context: Context) : AttendanceExportWriter {

    override fun write(format: AttendanceExportFormat, month: YearMonth, export: AttendancePersonalExport): File {
        val bytes = when (format) {
            AttendanceExportFormat.PDF -> AttendanceExportPdf(export, printedOn = Instant.now()).render()
            AttendanceExportFormat.XLSX -> AttendanceExportSheet.xlsx(export.days)
            AttendanceExportFormat.CSV -> AttendanceExportSheet.csv(export.days)
        }
        val folder = File(context.cacheDir, EXPORT_FOLDER).apply { mkdirs() }
        return File(folder, format.fileName(month)).apply { writeBytes(bytes) }
    }

    private companion object {
        const val EXPORT_FOLDER = "attendance_export"
    }
}

/** Hands a written download to the share sheet, as iOS hands it to its own. */
fun shareAttendanceExport(context: Context, file: File, format: AttendanceExportFormat) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = format.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan rekap presensi"))
}
