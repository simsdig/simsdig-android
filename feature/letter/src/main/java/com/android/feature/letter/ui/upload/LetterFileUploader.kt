package com.android.feature.letter.ui.upload

import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlin.coroutines.cancellation.CancellationException

sealed interface LetterUploadResult {
    data class Done(val key: String) : LetterUploadResult
    data class Failed(val message: String) : LetterUploadResult
}

/** Presign with [presignedType] (`LETTER`, `DISPOSITION`), then PUT the bytes; the staged key comes back. */
class LetterFileUploader(
    private val createPresigned: CreatePresignedUrlUseCase,
    private val client: OkHttpClient,
    private val io: CoroutineDispatcher,
    private val presignedType: String,
) {

    suspend fun upload(bytes: ByteArray, fileName: String, mimeType: String): LetterUploadResult {
        val request = CreatePresigned(
            fileName = fileName,
            fileSize = bytes.size.toLong(),
            type = presignedType,
            fileType = mimeType,
        )
        val resource = createPresigned(request).firstOrNull { it !is Resource.Loading }
        if (resource is Resource.Error) {
            return LetterUploadResult.Failed(resource.message ?: "Gagal menyiapkan unggahan")
        }
        val uploadUrl = resource?.data?.uploadUrl
        // The staged key, not the preview URL, goes back so the server can promote the file.
        val key = resource?.data?.key
        if (uploadUrl == null || key == null) return LetterUploadResult.Failed("Gagal mendapatkan URL unggahan")

        return if (put(uploadUrl, bytes, mimeType)) {
            LetterUploadResult.Done(key)
        } else {
            LetterUploadResult.Failed("Gagal mengunggah berkas ke server")
        }
    }

    private suspend fun put(url: String, bytes: ByteArray, mimeType: String): Boolean = withContext(io) {
        try {
            val contentType = mimeType.ifEmpty { "application/octet-stream" }
            val body = bytes.toRequestBody(contentType.toMediaTypeOrNull())
            val request = Request.Builder().url(url).put(body).addHeader("Content-Type", contentType).build()
            client.newCall(request).execute().use { it.isSuccessful }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }
}
