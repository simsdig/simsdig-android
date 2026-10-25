package com.android.core.designsystem.components.preview

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.core.net.toUri
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType

/** [url] must be directly fetchable: DownloadManager runs outside the app and carries no session. */
fun downloadFile(context: Context, url: String, fileName: String) {
    if (url.isBlank()) return

    try {
        val request = DownloadManager.Request(url.toUri())
            .setTitle(fileName)
            .setDescription("Sedang mengunduh berkas...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        downloadManager.enqueue(request)

        ToastManager.showToastGlobal("Unduhan dimulai...", ToastType.INFO)
    } catch (e: Exception) {
        ToastManager.showToastGlobal("Gagal mengunduh berkas: ${e.message}", ToastType.ERROR)
    }
}
