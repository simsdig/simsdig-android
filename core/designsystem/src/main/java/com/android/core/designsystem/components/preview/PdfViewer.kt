package com.android.core.designsystem.components.preview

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
 * Downloads a PDF to the cache directory and renders every page into a scrolling column.
 *
 * Lives in `:core:designsystem` because more than one feature needs to show a PDF and a feature may
 * not depend on another feature. `:app`, `:feature:letter` and `:feature:lms` still carry their own
 * older copies — migrating those onto this one is deliberately not part of the ticket that moved it
 * here, so they are left untouched rather than half-converted.
 *
 * @param url a directly loadable URL. A private object must already have been exchanged for a
 *   presigned one — this downloader carries no session.
 * @param cacheKey what the on-disk cache is named after. Defaults to [url], but a presigned URL is
 *   different on every resolve (it carries a fresh signature and expiry), so a caller loading a
 *   private object should pass the stable object key instead — otherwise every open re-downloads
 *   the same file under a new name.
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
                    // Its own client, so it needs its own header: nothing built outside
                    // NetworkModule inherits UserAgentInterceptor, and a download left on OkHttp's
                    // default token is one more request the origin sees as a library (AND-101).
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
                errorMessage = "Gagal memuat PDF: ${e.localizedMessage}"
                isLoading = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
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
            horizontalAlignment = Alignment.CenterHorizontally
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
            // PdfRenderer allows one open page at a time per renderer, so concurrent page
            // composition has to be serialised or the second call throws.
            synchronized(pdfRenderer) {
                try {
                    val page = pdfRenderer.openPage(pageIndex)

                    // 2x scale keeps small text legible (minSdk 29 handles the memory fine)
                    val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)

                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bitmap = bmp
                } catch (_: Exception) {
                    // Leaves this page on its placeholder; the rest of the document still renders.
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
