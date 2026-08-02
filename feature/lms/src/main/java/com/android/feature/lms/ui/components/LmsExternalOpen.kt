package com.android.feature.lms.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Hands [url] to whatever app the device uses for it — the browser for a document link, the YouTube
 * or Meet app for their own domains. This is the Android side of iOS's `Link(destination:)`: LMS
 * content that can't be rendered in-app is opened out, never fed to a viewer that will fail on it.
 *
 * @return false when nothing installed can open it, so the caller can say so instead of doing
 *   nothing visible.
 */
fun Context.openUrlExternally(url: String): Boolean {
    if (url.isBlank()) return false
    return try {
        startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

/**
 * Opens a stored file reference in an external app.
 *
 * A material/attachment file lives behind an object key, and a private one's CDN URL answers `403`,
 * so the reference is exchanged for a short-lived presigned URL ([ResolveAssetUrlUseCase]) at tap
 * time — a presigned URL expires in 300 seconds, so it can't be resolved ahead of time. Failures
 * (no network, no permission, no app to open it) surface as a toast rather than a dead tap.
 */
@Composable
fun rememberFileOpener(
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject(),
): (String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context, scope, resolveAssetUrl) {
        { reference ->
            scope.launch {
                when (val resolved = resolveAssetUrl(reference)) {
                    is Resource.Success -> {
                        if (!context.openUrlExternally(resolved.data.orEmpty())) {
                            context.toast("Tidak ada aplikasi yang bisa membuka berkas ini")
                        }
                    }

                    else -> context.toast(resolved.message ?: "Gagal membuka berkas")
                }
            }
            Unit
        }
    }
}

/** Opens an absolute external link (a YouTube video, a meeting room) with no resolving step. */
@Composable
fun rememberLinkOpener(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { url ->
            if (!context.openUrlExternally(url)) {
                context.toast("Tidak ada aplikasi yang bisa membuka tautan ini")
            }
        }
    }
}

private fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
