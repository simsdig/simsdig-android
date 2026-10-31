package com.android.core.designsystem.components.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.android.core.common.AppUserAgent
import com.android.core.common.Constant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

/**
 * Downloads a PDF to the cache and renders every page. Lives here because a feature may not depend on
 * another feature.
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
            pdfFile != null -> PdfPages(
                file = pdfFile!!,
                onOpenFailed = { errorMessage = "Gagal memuat PDF" },
            )
        }
    }
}
