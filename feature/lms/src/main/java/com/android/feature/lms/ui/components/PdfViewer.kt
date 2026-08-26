package com.android.feature.lms.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.core.common.AppUserAgent
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.koin.compose.koinInject
import java.io.File
import java.io.FileOutputStream

/**
 * Downloads a PDF to cache and renders each page.
 *
 * @param url the stored reference for the attachment. Course material and submission files can live
 *   in a private bucket folder, whose CDN URL answers `403` — [ResolveAssetUrlUseCase] exchanges
 *   those for a short-lived presigned URL and passes public assets straight through, so this plain
 *   downloader never has to carry the session itself.
 */
@Composable
fun PdfViewer(
    url: String,
    modifier: Modifier = Modifier,
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject(),
) {
    val context = LocalContext.current
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isNotAPdf by remember { mutableStateOf(false) }

    LaunchedEffect(url) {
        pdfFile = null
        errorMessage = null
        isNotAPdf = false
        isLoading = true

        if (url.isBlank()) {
            isLoading = false
            return@LaunchedEffect
        }

        val resolvedUrl = when (val result = resolveAssetUrl(url)) {
            is Resource.Success -> result.data.orEmpty()
            else -> {
                errorMessage = result.message ?: "Gagal memuat PDF"
                isLoading = false
                return@LaunchedEffect
            }
        }

        withContext(Dispatchers.IO) {
            try {
                // Named after the stored reference, not the resolved URL: a presigned URL carries a
                // fresh signature on every resolve, so caching by it would re-download every open.
                val fileName = "lms_pdf_${url.hashCode()}.pdf"
                val file = File(context.cacheDir, fileName)
                if (!file.exists() || file.length() == 0L) {
                    val client = OkHttpClient()
                    // Its own client, so it needs its own header: nothing built outside
                    // NetworkModule inherits UserAgentInterceptor, and a download left on OkHttp's
                    // default token is one more request the origin sees as a library (AND-101).
                    val request = Request.Builder()
                        .url(resolvedUrl)
                        .header("User-Agent", AppUserAgent.forOkHttp(context))
                        .build()
                    val response = client.newCall(request).execute()
                    if (!response.isSuccessful) throw Exception("Gagal mengunduh PDF: ${response.code}")
                    response.body?.byteStream()?.use { input ->
                        FileOutputStream(file).use { output -> input.copyTo(output) }
                    }
                }
                pdfFile = file
                isLoading = false
            } catch (e: Exception) {
                errorMessage = "Gagal memuat PDF: ${e.localizedMessage}"
                isLoading = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            errorMessage != null -> Text(text = errorMessage ?: "Terjadi kesalahan", color = Color.Red)
            isNotAPdf -> NotAPdfNotice(url = url)
            pdfFile != null -> PdfRendererView(file = pdfFile!!, onNotAPdf = { isNotAPdf = true })
        }
    }
}

/**
 * The bytes downloaded fine but aren't a PDF, so there is nothing to render in-app. Rather than
 * leave the surface blank — which is exactly how a non-PDF attachment used to fail — say so and
 * offer the only thing that can still work: opening it in an app that understands the format.
 */
@Composable
private fun NotAPdfNotice(url: String) {
    val openFile = rememberFileOpener()
    Column(
        modifier = Modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Berkas ini bukan PDF, jadi tidak bisa ditampilkan di sini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = { openFile(url) }) {
            Text("Buka di aplikasi lain")
        }
    }
}

@Composable
private fun PdfRendererView(file: File, onNotAPdf: () -> Unit) {
    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember { mutableStateOf(0) }
    // One lock shared by the renders and by disposal. Not the renderer itself: it is nulled on the
    // way out, and a monitor that can disappear is no monitor at all.
    val renderLock = remember { Any() }

    DisposableEffect(file) {
        val fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try {
            PdfRenderer(fileDescriptor)
        } catch (e: Exception) {
            // PdfRenderer's constructor throws on anything that isn't a real PDF — an image, a
            // .docx, or an HTML error page served in place of the file.
            fileDescriptor.close()
            null
        }
        pdfRenderer = renderer
        pageCount = renderer?.pageCount ?: 0
        if (renderer == null) onNotAPdf()
        onDispose {
            // Disposal races an in-flight render. Cancelling the page coroutine does not interrupt a
            // thread already inside the synchronized block below, so without taking the same monitor
            // close() can run while a page is still open - which throws (AND-144).
            synchronized(renderLock) {
                runCatching { renderer?.close() }
            }
            // Runs whichever way close() went, so a failure there cannot leak the descriptor.
            runCatching { fileDescriptor.close() }
        }
    }

    if (pdfRenderer != null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(pageCount) { index ->
                PdfPage(pdfRenderer = pdfRenderer!!, renderLock = renderLock, pageIndex = index)
            }
        }
    }
}

@Composable
private fun PdfPage(pdfRenderer: PdfRenderer, renderLock: Any, pageIndex: Int) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pageIndex) {
        withContext(Dispatchers.Default) {
            synchronized(renderLock) {
                try {
                    val page = pdfRenderer.openPage(pageIndex)
                    // close() in a finally: createBitmap can fail with OutOfMemoryError, which is an
                    // Error and slips past the catch below. A page left open makes every later
                    // openPage throw, and turns closing the viewer into a guaranteed crash (AND-144).
                    val bmp = try {
                        val width = page.width * 2
                        val height = page.height * 2
                        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                            eraseColor(android.graphics.Color.WHITE)
                            page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    } finally {
                        page.close()
                    }
                    bitmap = bmp
                } catch (e: Exception) {
                    // ignore page render failure
                }
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Halaman ${pageIndex + 1}",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(Color.White),
            contentScale = ContentScale.FillWidth,
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp)
                .padding(16.dp)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(strokeWidth = 2.dp)
        }
    }
}
