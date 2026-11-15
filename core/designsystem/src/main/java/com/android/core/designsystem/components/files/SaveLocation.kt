package com.android.core.designsystem.components.files

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.android.core.common.AppUserAgent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.OutputStream

/**
 * Below API 29 a write to the public Downloads folder needs WRITE_EXTERNAL_STORAGE, through
 * MediaStore or DownloadManager alike, so there the user picks the place instead through
 * [rememberSaveLocationPicker], which needs no permission.
 */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.Q)
val savesToPublicDownloads: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

/** Asks the user where to save a new file. Register it outside any dialog that closes on save. */
@Stable
class SaveLocationPicker internal constructor(private val context: Context) {

    internal var launcher: ManagedActivityResultLauncher<SaveRequest, Uri?>? = null
    private var pending: CompletableDeferred<Uri?>? = null

    /**
     * Returns null when the user cancels, or at once while another pick is still open. Throws when
     * no app on the phone can pick a location.
     */
    suspend fun pick(fileName: String, mimeType: String): Uri? {
        val launcher = checkNotNull(launcher) { "SaveLocationPicker is not registered" }
        // A second picker would stack on the first and the two results would cross.
        if (pending != null) return null
        val result = CompletableDeferred<Uri?>().also { pending = it }
        try {
            launcher.launch(SaveRequest(fileName, mimeType))
        } catch (e: ActivityNotFoundException) {
            pending = null
            throw IOException("Tidak ada aplikasi untuk memilih lokasi simpan", e)
        }
        return try {
            result.await()
        } finally {
            if (pending === result) pending = null
        }
    }

    internal fun onResult(uri: Uri?) {
        val waiting = pending
        if (waiting != null) {
            waiting.complete(uri)
        } else if (uri != null) {
            // The activity was recreated while the picker was open, so nothing is left to write
            // the file; the empty document the picker created would otherwise stay behind.
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
        }
    }
}

@Composable
fun rememberSaveLocationPicker(): SaveLocationPicker {
    val context = LocalContext.current.applicationContext
    val picker = remember(context) { SaveLocationPicker(context) }
    val launcher = rememberLauncherForActivityResult(CreateDocumentOfType()) { picker.onResult(it) }
    SideEffect { picker.launcher = launcher }
    return picker
}

internal data class SaveRequest(val fileName: String, val mimeType: String)

// ActivityResultContracts.CreateDocument fixes the MIME type when the contract is built; each
// request here carries its own.
private class CreateDocumentOfType : ActivityResultContract<SaveRequest, Uri?>() {

    override fun createIntent(context: Context, input: SaveRequest): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.mimeType)
            .putExtra(Intent.EXTRA_TITLE, input.fileName)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}

/**
 * Writes into a document the picker just created. When this throws, including on cancellation,
 * the document has been deleted, because the picker had already left an empty file behind.
 */
suspend fun writeToDocument(context: Context, uri: Uri, write: (OutputStream) -> Unit) {
    val resolver = context.contentResolver
    try {
        withContext(Dispatchers.IO) {
            resolver.openOutputStream(uri)?.use(write) ?: throw IOException("Gagal membuka berkas tujuan")
        }
    } catch (e: Throwable) {
        discardDocument(context, uri)
        throw e
    }
}

/** Deletes a document the picker created that will not be written after all. */
suspend fun discardDocument(context: Context, uri: Uri) {
    withContext(NonCancellable + Dispatchers.IO) {
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
    }
}

/**
 * [url] must be directly fetchable, as for DownloadManager: no session is sent. When this throws,
 * including on cancellation, the document has been deleted.
 */
suspend fun downloadToDocument(context: Context, uri: Uri, url: String) {
    try {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", AppUserAgent.forOkHttp(context))
            .build()
        val call = downloadClient.newCall(request)
        coroutineScope {
            // execute() blocks and ignores coroutine cancellation; cancelling the call is what
            // stops it. UNDISPATCHED so the finally is armed before the fetch can start.
            val cancelOnLeave = launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    call.cancel()
                }
            }
            try {
                fetchInto(context, uri, call)
            } finally {
                cancelOnLeave.cancel()
            }
        }
    } catch (e: Throwable) {
        discardDocument(context, uri)
        throw e
    }
}

private suspend fun fetchInto(context: Context, uri: Uri, call: Call) {
    writeToDocument(context, uri) { output ->
        call.execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Berkas kosong")
            body.byteStream().use { it.copyTo(output) }
        }
    }
}

// Built outside NetworkModule, so the school's Authorization header never reaches a presigned or
// CDN host.
private val downloadClient by lazy { OkHttpClient() }

fun mimeTypeForFileName(fileName: String): String =
    mimeTypeForFileName(fileName) { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }

internal fun mimeTypeForFileName(fileName: String, byExtension: (String) -> String?): String =
    fileName.substringAfterLast('.', missingDelimiterValue = "")
        .lowercase()
        .takeIf { it.isNotEmpty() }
        ?.let(byExtension)
        ?: GENERIC_MIME_TYPE

private const val GENERIC_MIME_TYPE = "application/octet-stream"
