package com.android.feature.attendance.util

import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

sealed interface EvidenceUpload {
    data class Staged(val key: String) : EvidenceUpload

    data object Offline : EvidenceUpload

    data class Refused(val message: String) : EvidenceUpload
}

class AttendanceEvidenceUploader(
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val uploadOkHttpClient: OkHttpClient
) {

    suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        contentType: String = AttendancePhoto.MIME_TYPE
    ): EvidenceUpload {
        val presigned = createPresignedUrlUseCase(
            CreatePresigned(
                fileName = fileName,
                fileSize = bytes.size.toLong(),
                type = AttendancePhoto.PRESIGNED_TYPE,
                fileType = contentType
            )
        ).first { it !is Resource.Loading }

        if (presigned is Resource.Error) {
            return if (presigned.isOffline) {
                EvidenceUpload.Offline
            } else {
                EvidenceUpload.Refused(presigned.message ?: "Foto bukti gagal disiapkan")
            }
        }
        val data = (presigned as? Resource.Success)?.data
        val uploadUrl = data?.uploadUrl
        val key = data?.key
        if (uploadUrl == null || key == null) return EvidenceUpload.Refused("Foto bukti gagal disiapkan")

        // Only a PUT that never got an answer is the connection. One storage answered and refused
        // (an expired signature, a size it will not take) would be refused again on every retry,
        // so it is reported as such rather than as "try again when online".
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(uploadUrl)
                    .put(bytes.toRequestBody(contentType.toMediaTypeOrNull()))
                    .addHeader("Content-Type", contentType)
                    .build()
                uploadOkHttpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        EvidenceUpload.Staged(key)
                    } else {
                        EvidenceUpload.Refused("Penyimpanan menolak foto bukti (HTTP ${response.code})")
                    }
                }
            } catch (e: IOException) {
                EvidenceUpload.Offline
            } catch (e: IllegalArgumentException) {
                // A malformed upload URL off the presign; a retry would get the same one.
                EvidenceUpload.Refused("Foto bukti gagal disiapkan")
            }
        }
    }
}
