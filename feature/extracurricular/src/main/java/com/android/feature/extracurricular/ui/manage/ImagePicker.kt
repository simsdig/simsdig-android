package com.android.feature.extracurricular.ui.manage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the picker hands back once the bytes are in hand. */
data class PickedImage(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
    /** The local file, shown as the preview until the saved record answers with a CDN URL. */
    val previewUri: String,
) {
    // ByteArray gives this class reference equality by default, which would make two reads of the
    // same file compare unequal. Nothing here is used as a key, so the pair is defined explicitly
    // rather than left to surprise a later caller.
    override fun equals(other: Any?): Boolean =
        this === other || (other is PickedImage && previewUri == other.previewUri)

    override fun hashCode(): Int = previewUri.hashCode()
}

/**
 * The system photo picker, wired to hand back the bytes rather than a Uri.
 *
 * The read happens off the main thread: an image can be several megabytes, and the upload that
 * follows needs the bytes in memory anyway — the presigned PUT is a plain body, not a stream from
 * a content provider the upload client has no permission to reopen later.
 *
 * Returns a launcher: call it with the target the picked image belongs to.
 */
@Composable
fun rememberImagePicker(
    onPicked: (ImageTarget, PickedImage) -> Unit,
    onFailed: (String) -> Unit,
): (ImageTarget) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<ImageTarget?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val pickedFor = target ?: return@rememberLauncherForActivityResult
        target = null
        if (uri == null) return@rememberLauncherForActivityResult

        scope.launch {
            val image = withContext(Dispatchers.IO) { context.readImage(uri) }
            if (image == null) onFailed("Gagal membaca gambar") else onPicked(pickedFor, image)
        }
    }

    return { requested ->
        target = requested
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

private fun Context.readImage(uri: Uri): PickedImage? = runCatching {
    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    PickedImage(
        fileName = displayName(uri) ?: "gambar.jpg",
        // The server validates the MIME against its own allowlist, so a provider that will not say
        // gets the safest guess rather than an empty string it would reject outright.
        mimeType = contentResolver.getType(uri) ?: "image/jpeg",
        bytes = bytes,
        previewUri = uri.toString(),
    )
}.getOrNull()

private fun Context.displayName(uri: Uri): String? = runCatching {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()
