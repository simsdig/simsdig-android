package com.android.feature.lms.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.android.feature.lms.domain.model.ReportDownload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Do not use FileProvider here: :app's file_paths.xml only maps the cache dir, not Downloads.
object ReportExporter {

    @RequiresApi(Build.VERSION_CODES.Q)
    suspend fun saveToDownloads(context: Context, report: ReportDownload): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, report.fileName)
            put(MediaStore.Downloads.MIME_TYPE, report.mimeType)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Gagal membuat file di Downloads")
        resolver.openOutputStream(uri)?.use { it.write(report.bytes) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        uri
    }

    fun share(context: Context, uri: Uri, mimeType: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan laporan"))
    }
}
