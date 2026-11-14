package com.android.feature.lms.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.designsystem.components.preview.rememberDownloadFile
import com.android.feature.lms.domain.model.LmsAttachment
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File
import java.io.IOException

/** Returns false when no installed app can open [url], so the caller can say so. */
fun Context.openUrlExternally(url: String): Boolean {
    if (url.isBlank()) return false
    return try {
        startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

// Resolved at tap time: a private object's CDN URL answers 403 and a presigned URL expires in 300 seconds.
@Composable
fun rememberFileOpener(
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject(),
): (String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context, scope, resolveAssetUrl) {
        { reference ->
            scope.launch {
                when (val resolved = resolveAssetUrl(reference)) {
                    is Resource.Success -> {
                        if (!context.openUrlExternally(resolved.data.orEmpty())) {
                            context.toast("Tidak ada aplikasi yang bisa membuka berkas ini")
                        }
                    }

                    else -> context.toast(resolved.message ?: "Gagal membuka berkas")
                }
            }
            Unit
        }
    }
}

/**
 * Opens a file in the app the phone has for its type (SG-458). The file is downloaded into the cache
 * first and handed over as a `content://` URI with its mime type: an `https://` URL with no type only
 * matches the browser, which downloads it instead of opening Word or Excel.
 */
@Composable
internal fun rememberAttachmentOpener(
    onNoApp: (LmsAttachment) -> Unit,
    onBusyChange: (LmsAttachment, Boolean) -> Unit,
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject(),
): (LmsAttachment) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnNoApp by rememberUpdatedState(onNoApp)
    val currentOnBusyChange by rememberUpdatedState(onBusyChange)
    return remember(context, scope, resolveAssetUrl) {
        { attachment ->
            scope.launch {
                currentOnBusyChange(attachment, true)
                try {
                    when (val resolved = resolveAssetUrl(attachment.url)) {
                        is Resource.Success -> {
                            val extension = attachment.displayName.substringAfterLast('.', "").lowercase()
                            val file = cachedAttachment(
                                context = context,
                                reference = attachment.url,
                                resolvedUrl = resolved.data.orEmpty(),
                                prefix = "lms_file",
                                extension = extension.ifBlank { "bin" },
                            )
                            val mimeType = viewMimeType(attachment.mimeType, extension) {
                                MimeTypeMap.getSingleton().getMimeTypeFromExtension(it)
                            }
                            if (!context.openFileExternally(file, mimeType)) currentOnNoApp(attachment)
                        }

                        else -> context.toast(resolved.message ?: "Gagal membuka berkas")
                    }
                } catch (e: IOException) {
                    context.toast("Gagal mengunduh berkas. Periksa koneksi lalu coba lagi.")
                } catch (e: IllegalArgumentException) {
                    context.toast("Gagal membuka berkas")
                } finally {
                    currentOnBusyChange(attachment, false)
                }
            }
            Unit
        }
    }
}

/**
 * The type the viewing app is matched on: the stored one unless it says nothing, then the
 * extension's, then any type, so the chooser still lists apps that open everything.
 */
internal fun viewMimeType(stored: String, extension: String, fromExtension: (String) -> String?): String =
    stored.trim().lowercase().takeIf { it.isNotEmpty() && it != GENERIC_MIME_TYPE }
        ?: extension.takeIf { it.isNotEmpty() }?.let(fromExtension)
        ?: "*/*"

private const val GENERIC_MIME_TYPE = "application/octet-stream"

private fun Context.openFileExternally(file: File, mimeType: String): Boolean {
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

/** Saves the file to Downloads; resolved at tap time for the same reason as [rememberFileOpener]. */
@Composable
fun rememberFileDownloader(
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject(),
): (reference: String, fileName: String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val download = rememberDownloadFile()
    return remember(context, scope, resolveAssetUrl, download) {
        { reference, fileName ->
            scope.launch {
                when (val resolved = resolveAssetUrl(reference)) {
                    // The download carries no session, which a presigned URL does not need.
                    is Resource.Success -> download(resolved.data.orEmpty(), downloadName(fileName))
                    else -> context.toast(resolved.message ?: "Gagal mengunduh berkas")
                }
            }
            Unit
        }
    }
}

/** DownloadManager refuses a name with a path separator; a blank name falls back to "Lampiran". */
internal fun downloadName(fileName: String): String =
    fileName.replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_").trim().ifBlank { "Lampiran" }

@Composable
fun rememberLinkOpener(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { url ->
            if (!context.openUrlExternally(url)) {
                context.toast("Tidak ada aplikasi yang bisa membuka tautan ini")
            }
        }
    }
}

private fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
