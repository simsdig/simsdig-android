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

/** Returns false when no installed app can open [url], so the caller can say so. */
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

// Resolved at tap time: a private object's CDN URL answers 403 and a presigned URL expires in 300 seconds.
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
