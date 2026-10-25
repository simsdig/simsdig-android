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

enum class AttendanceExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    @DrawableRes val icon: Int
) {
    PDF("PDF", "pdf", "application/pdf", R.drawable.ic_ph_file_pdf),
    XLSX("Excel", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", R.drawable.ic_ph_file_xls),
    CSV("CSV", "csv", "text/csv", R.drawable.ic_ph_file_csv);

    fun fileName(month: YearMonth): String = "presensi_saya_${month.atDay(1)}_${month.atEndOfMonth()}.$extension"
}

fun interface AttendanceExportWriter {
    fun write(format: AttendanceExportFormat, month: YearMonth, export: AttendancePersonalExport): File
}

/** Writes into the cache folder `:app`'s FileProvider shares, replacing the last download of the same name. */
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

fun shareAttendanceExport(context: Context, file: File, format: AttendanceExportFormat) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = format.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan rekap presensi"))
}
