package com.android.feature.letter.util

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast

/**
 * Enqueues a file download through the system [DownloadManager]. Feature-local copy of the legacy
 * `:app` `downloadFile` util — the global `ToastManager` host lives in `:app`, so this variant uses
 * a plain Android [Toast] for the "download started" / error feedback instead.
 */
fun downloadFile(context: Context, url: String, fileName: String) {
    try {
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(fileName)
            .setDescription("Sedang mengunduh lampiran...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        downloadManager.enqueue(request)

        if (url.isNotEmpty()) {
            Toast.makeText(context, "Unduhan dimulai...", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Gagal mengunduh file: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
