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

data class PickedImage(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val previewUri: String,
) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is PickedImage && previewUri == other.previewUri)

    override fun hashCode(): Int = previewUri.hashCode()
}

/** Bytes are read off the main thread and returned: the presigned PUT is a plain body, and the upload client cannot reopen a content provider. */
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
        // The server validates MIME against an allowlist, so fall back to a safe guess rather than an empty string.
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
