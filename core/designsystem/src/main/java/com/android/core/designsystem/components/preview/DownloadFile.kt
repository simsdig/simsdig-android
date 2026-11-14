package com.android.core.designsystem.components.preview

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.android.core.designsystem.components.files.downloadToDocument
import com.android.core.designsystem.components.files.mimeTypeForFileName
import com.android.core.designsystem.components.files.rememberSaveLocationPicker
import com.android.core.designsystem.components.files.savesToPublicDownloads
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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

/**
 * Downloads a URL to the phone. From API 29 it hands off to [enqueue]; below that the
 * user picks the place and the app fetches the file itself, so it stops if the screen is left.
 * Remember it outside any dialog that closes on download.
 */
@Composable
fun rememberDownloadFile(
    enqueue: (context: Context, url: String, fileName: String) -> Unit = ::downloadFile,
): (url: String, fileName: String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberSaveLocationPicker()
    val currentEnqueue by rememberUpdatedState(enqueue)

    return remember(context, scope, picker) {
        { url, fileName ->
            if (savesToPublicDownloads) {
                currentEnqueue(context, url, fileName)
            } else if (url.isNotBlank()) {
                scope.launch {
                    var started = false
                    try {
                        val target = picker.pick(fileName, mimeTypeForFileName(fileName)) ?: return@launch
                        ToastManager.showToastGlobal("Unduhan dimulai...", ToastType.INFO)
                        started = true
                        downloadToDocument(context, target, url)
                        ToastManager.showToastGlobal("Berkas tersimpan: $fileName", ToastType.SUCCESS)
                    } catch (e: CancellationException) {
                        // Unlike DownloadManager, this download stops with the screen; say so, since
                        // "Unduhan dimulai..." was already shown.
                        if (started) {
                            ToastManager.showToastGlobal("Unduhan dibatalkan: $fileName", ToastType.ERROR)
                        }
                        throw e
                    } catch (e: Exception) {
                        ToastManager.showToastGlobal("Gagal mengunduh berkas: ${e.message}", ToastType.ERROR)
                    }
                }
            }
        }
    }
}
