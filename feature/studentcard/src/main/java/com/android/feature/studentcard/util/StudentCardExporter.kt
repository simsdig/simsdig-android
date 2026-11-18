package com.android.feature.studentcard.util

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.android.core.designsystem.components.files.savesToPublicDownloads
import com.android.core.designsystem.components.files.writeToDocument
import com.android.feature.studentcard.domain.model.StudentCardDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object StudentCardExporter {

    /** Writes to [destination] when the user picked one, otherwise to the public Downloads folder. */
    suspend fun save(context: Context, document: StudentCardDocument, destination: Uri?): Uri {
        if (destination != null) {
            writeToDocument(context, destination) { it.write(document.bytes) }
            return destination
        }
        if (!savesToPublicDownloads) error("Pilih lokasi simpan kartu pelajar")
        return saveToDownloads(context, document)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun saveToDownloads(context: Context, document: StudentCardDocument): Uri =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val pending = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, document.fileName)
                put(MediaStore.Downloads.MIME_TYPE, document.mimeType)
                // Held pending until the bytes are all written, so a file manager never lists a
                // half-written card.
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, pending)
                ?: error("Gagal membuat berkas di folder Download")

            resolver.openOutputStream(uri)?.use { it.write(document.bytes) }
                ?: error("Gagal menulis berkas kartu pelajar")

            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            uri
        }

    fun open(context: Context, uri: Uri, mimeType: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
