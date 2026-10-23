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

/** [url] is the stored reference, not a URL: a private object's CDN URL answers 403 until presigned. */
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
                // Keyed by the reference: a presigned URL changes on every resolve.
                val fileName = "lms_pdf_${url.hashCode()}.pdf"
                val file = File(context.cacheDir, fileName)
                if (!file.exists() || file.length() == 0L) {
                    val client = OkHttpClient()
                    // Not from NetworkModule, so it sets the User-Agent itself (AND-101).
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
    // Shared by renders and disposal; not the renderer, which is nulled on the way out.
    val renderLock = remember { Any() }

    DisposableEffect(file) {
        val fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try {
            PdfRenderer(fileDescriptor)
        } catch (e: Exception) {
            // Throws on anything that is not a real PDF, such as an HTML error page.
            fileDescriptor.close()
            null
        }
        pdfRenderer = renderer
        pageCount = renderer?.pageCount ?: 0
        if (renderer == null) onNotAPdf()
        onDispose {
            // Take the render lock: close() during an open page throws (AND-144).
            synchronized(renderLock) {
                runCatching { renderer?.close() }
            }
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
                    // finally: OutOfMemoryError escapes the catch below, and a page left open breaks every later openPage (AND-144).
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
