package com.android.feature.studentcard.util

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import com.android.feature.studentcard.domain.model.StudentCardDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes the card to the public Downloads collection and hands it to whatever the phone opens PDFs
 * with.
 *
 * Downloads, not the app's own cache, is the point of the whole download action: the card needs a
 * connection and there is no offline copy inside the app, so the file has to survive somewhere the
 * student can reach without SIMSDIG installed — a file manager, a PDF reader, a print shop's
 * computer (AND-106).
 *
 * minSdk is 29, so `MediaStore.Downloads` is always available: no legacy branch and no
 * `WRITE_EXTERNAL_STORAGE`. Deliberately not `FileProvider` — :app's `file_paths.xml` maps the cache
 * directory only, which is exactly the place this file must not end up. Deliberately not
 * `DownloadManager` either: it runs outside the app and carries no session, and this PDF exists only
 * for the duration of an authenticated request.
 */
object StudentCardExporter {

    suspend fun saveToDownloads(context: Context, document: StudentCardDocument): Uri =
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

    /**
     * Opens the saved file in another app. Returns false when the phone has nothing that reads
     * PDFs — the file is still in Downloads, so the caller says that instead of reporting a failure.
     */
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
