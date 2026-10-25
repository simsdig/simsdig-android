package com.android.feature.letter.ui.components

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
import com.android.core.common.AppUserAgent
import com.android.core.common.Constant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

/**
 * A presigned [url] changes on every resolve, so pass the stable object key as [cacheKey] or every
 * open re-downloads the file.
 */
@Composable
fun PdfViewer(
    url: String,
    modifier: Modifier = Modifier,
    cacheKey: String = url
) {
    val context = LocalContext.current
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(url) {
        if (url.isBlank()) {
            isLoading = false
            return@LaunchedEffect
        }

        withContext(Dispatchers.IO) {
            try {
                val fullUrl = Constant.getAssetUrl(url)
                
                val fileName = "temp_pdf_${cacheKey.hashCode()}.pdf"
                val file = File(context.cacheDir, fileName)

                if (!file.exists() || file.length() == 0L) {
                    val client = OkHttpClient()
                    // Built outside NetworkModule, so it needs its own User-Agent (AND-101).
                    val request = Request.Builder()
                        .url(fullUrl)
                        .header("User-Agent", AppUserAgent.forOkHttp(context))
                        .build()
                    val response = client.newCall(request).execute()

                    if (!response.isSuccessful) {
                        throw Exception("Gagal mengunduh PDF: ${response.code}")
                    }

                    response.body?.byteStream()?.use { input ->
                        FileOutputStream(file).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                pdfFile = file
                isLoading = false
            } catch (e: Exception) {
                e.printStackTrace()
                errorMessage = "Gagal memuat PDF: ${e.localizedMessage}"
                isLoading = false
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (isLoading) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        } else if (errorMessage != null) {
            Text(text = errorMessage ?: "Terjadi kesalahan", color = Color.Red)
        } else if (pdfFile != null) {
            PdfRendererView(file = pdfFile!!)
        }
    }
}

@Composable
private fun PdfRendererView(file: File) {
    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember { mutableStateOf(0) }
    // Not the renderer itself as the monitor: it is nulled on dispose.
    val renderLock = remember { Any() }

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
            // Races an in-flight render: close() with a page open throws (AND-144).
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
            horizontalAlignment = Alignment.CenterHorizontally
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
                    // finally: OutOfMemoryError slips past the catch, and a page left open crashes later (AND-144).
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
                    e.printStackTrace()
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
            contentScale = ContentScale.FillWidth
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp)
                .padding(16.dp)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(strokeWidth = 2.dp)
        }
    }
}
