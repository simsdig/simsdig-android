package com.android.coreapp.utils

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
            CoroutineScope(Dispatchers.Main).launch {
                ToastManager.showToast("Unduhan dimulai...", ToastType.INFO)
            }
        }

    } catch (e: Exception) {
        CoroutineScope(Dispatchers.Main).launch {
            ToastManager.showToast("Gagal mengunduh file: ${e.message}", ToastType.ERROR)
        }
    }
}