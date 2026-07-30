package com.android.feature.lms.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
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

    LaunchedEffect(url) {
        pdfFile = null
        errorMessage = null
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
                    val request = Request.Builder().url(resolvedUrl).build()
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
            pdfFile != null -> PdfRendererView(file = pdfFile!!)
        }
    }
}

@Composable
private fun PdfRendererView(file: File) {
    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember { mutableStateOf(0) }

    DisposableEffect(file) {
        val fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try {
            PdfRenderer(fileDescriptor)
        } catch (e: Exception) {
            fileDescriptor.close()
            null
        }
        pdfRenderer = renderer
        pageCount = renderer?.pageCount ?: 0
        onDispose {
            renderer?.close()
            fileDescriptor.close()
        }
    }

    if (pdfRenderer != null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(pageCount) { index ->
                PdfPage(pdfRenderer = pdfRenderer!!, pageIndex = index)
            }
        }
    }
}

@Composable
private fun PdfPage(pdfRenderer: PdfRenderer, pageIndex: Int) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pageIndex) {
        withContext(Dispatchers.Default) {
            synchronized(pdfRenderer) {
                try {
                    val page = pdfRenderer.openPage(pageIndex)
                    val width = page.width * 2
                    val height = page.height * 2
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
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
