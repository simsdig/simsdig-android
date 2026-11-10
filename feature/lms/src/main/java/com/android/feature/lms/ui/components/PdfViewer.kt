package com.android.feature.lms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.designsystem.components.preview.PdfOpenFailure
import com.android.core.designsystem.components.preview.PdfPages
import org.koin.compose.koinInject
import java.io.File
import java.io.IOException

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

        try {
            pdfFile = cachedAttachment(context, url, resolvedUrl, prefix = "lms_pdf", extension = "pdf")
        } catch (e: IOException) {
            errorMessage = "Gagal memuat PDF: ${e.localizedMessage}"
        } catch (e: IllegalArgumentException) {
            errorMessage = "Gagal memuat PDF: tautan berkas tidak valid"
        }
        isLoading = false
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
            pdfFile != null -> PdfPages(
                file = pdfFile!!,
                onOpenFailed = { failure ->
                    when (failure) {
                        PdfOpenFailure.NotAPdf -> isNotAPdf = true
                        PdfOpenFailure.Unreadable -> errorMessage = "Gagal memuat PDF"
                    }
                },
            )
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
