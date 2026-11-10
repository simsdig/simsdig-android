package com.android.feature.lms.ui.components

import android.content.Context
import com.android.core.common.AppUserAgent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * Downloads [resolvedUrl] into the cache once and returns the copy. Keyed by [reference], since a
 * presigned URL changes on every resolve. The bytes land in a temporary file first, so a dropped
 * connection never leaves a half file that the next open would take as complete.
 */
internal suspend fun cachedAttachment(
    context: Context,
    reference: String,
    resolvedUrl: String,
    prefix: String,
    extension: String,
): File = withContext(Dispatchers.IO) {
    val file = File(context.cacheDir, "${prefix}_${reference.hashCode()}.$extension")
    if (file.exists() && file.length() > 0L) return@withContext file

    val partial = File(context.cacheDir, "${file.name}.part")
    // Not from NetworkModule, so it sets the User-Agent itself (AND-101).
    val request = Request.Builder()
        .url(resolvedUrl)
        .header("User-Agent", AppUserAgent.forOkHttp(context))
        .build()
    try {
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty body")
            body.byteStream().use { input -> partial.outputStream().use { output -> input.copyTo(output) } }
        }
        if (!partial.renameTo(file)) throw IOException("Cannot store ${file.name}")
    } finally {
        partial.delete()
    }
    file
}

private val httpClient by lazy { OkHttpClient() }
