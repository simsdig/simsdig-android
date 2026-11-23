package com.android.feature.letter.ui.disposition

import kotlin.coroutines.cancellation.CancellationException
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

sealed interface DispositionUploadResult {
    data class Done(val key: String) : DispositionUploadResult
    data class Failed(val message: String) : DispositionUploadResult
}

/** Presign with type `DISPOSITION`, then PUT the bytes, the way the letter form uploads attachments. */
class DispositionUploader(
    private val createPresigned: CreatePresignedUrlUseCase,
    private val client: OkHttpClient,
    private val io: CoroutineDispatcher,
) {

    suspend fun upload(bytes: ByteArray, fileName: String, mimeType: String): DispositionUploadResult {
        val request = CreatePresigned(
            fileName = fileName,
            fileSize = bytes.size.toLong(),
            type = PRESIGNED_TYPE,
            fileType = mimeType,
        )
        val resource = createPresigned(request).firstOrNull { it !is Resource.Loading }
        if (resource is Resource.Error) {
            return DispositionUploadResult.Failed(resource.message ?: "Gagal menyiapkan unggahan")
        }
        val uploadUrl = resource?.data?.uploadUrl
        // The staged key, not the preview URL, goes back so the server can promote the file.
        val key = resource?.data?.key
        if (uploadUrl == null || key == null) return DispositionUploadResult.Failed("Gagal mendapatkan URL unggahan")

        return if (put(uploadUrl, bytes, mimeType)) {
            DispositionUploadResult.Done(key)
        } else {
            DispositionUploadResult.Failed("Gagal mengunggah berkas ke server")
        }
    }

    private suspend fun put(url: String, bytes: ByteArray, mimeType: String): Boolean = withContext(io) {
        try {
            val body = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
            val request = Request.Builder().url(url).put(body).addHeader("Content-Type", mimeType).build()
            client.newCall(request).execute().use { it.isSuccessful }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        const val PRESIGNED_TYPE = "DISPOSITION"
    }
}
