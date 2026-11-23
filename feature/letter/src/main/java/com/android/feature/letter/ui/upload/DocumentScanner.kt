package com.android.feature.letter.ui.upload

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.android.core.common.files.PickedFile
import com.android.core.common.files.readPickedFile
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ACCEPTED_MIME_TYPES = arrayOf("application/pdf", "image/jpeg", "image/png")

/**
 * Opens the ML Kit document scanner. The returned lambda takes the page limit of that scan, so one
 * helper serves several targets (each requirement has its own room left). Pages arrive in order as
 * JPEG files, each with a name and type, to hand to an [AttachmentUploader].
 */
@Composable
fun rememberDocumentScanner(
    onPages: (List<PickedFile>) -> Unit,
    onError: (String) -> Unit,
): (pageLimit: Int) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPages = rememberUpdatedState(onPages)
    val currentOnError = rememberUpdatedState(onError)

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val pages = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pages.orEmpty()
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                pages.mapIndexed { index, page ->
                    context.contentResolver.readPickedFile(page.imageUri, MAX_READ_BYTES).asScannedPage(index)
                }
            }
            if (picked.isNotEmpty()) currentOnPages.value(picked)
        }
    }

    return { pageLimit ->
        val activity = context.findActivity()
        if (activity != null && pageLimit > 0) {
            val options = GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .setPageLimit(pageLimit)
                .build()
            GmsDocumentScanning.getClient(options)
                .getStartScanIntent(activity)
                .addOnSuccessListener { sender -> launcher.launch(IntentSenderRequest.Builder(sender).build()) }
                .addOnFailureListener { currentOnError.value("Pemindai dokumen tidak bisa dibuka") }
        }
    }
}

/** The system file picker for pdf, jpeg and png; the returned lambda opens it. */
@Composable
fun rememberFilePicker(onPicked: (List<PickedFile>) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPicked = rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                uris.map { context.contentResolver.readPickedFile(it, MAX_READ_BYTES) }
            }
            if (picked.isNotEmpty()) currentOnPicked.value(picked)
        }
    }
    return { launcher.launch(ACCEPTED_MIME_TYPES) }
}

// The scanner hands over a content URI that may have no display name or type; every page needs both.
private fun PickedFile.asScannedPage(index: Int): PickedFile {
    if (this !is PickedFile.Read || (!name.isNullOrBlank() && !mimeType.isNullOrBlank())) return this
    val pageName = name?.takeIf { it.isNotBlank() } ?: "scan-${System.currentTimeMillis()}-${index + 1}.jpg"
    return PickedFile.Read(pageName, mimeType?.takeIf { it.isNotBlank() } ?: "image/jpeg", bytes)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
