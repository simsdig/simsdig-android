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

/** How staging one evidence photo ended. */
sealed interface EvidenceUpload {
    /** The staging key a submission sends as `photoKey`. */
    data class Staged(val key: String) : EvidenceUpload

    /** No connection; nothing to retry but the whole submission, later. */
    data object Offline : EvidenceUpload

    /** The server refused it, in its own words. Resending the same file would be refused again. */
    data class Refused(val message: String) : EvidenceUpload
}

/**
 * Stages the evidence photo of a self-submission (KB SG-A-12 rule 89) through `/presigned` with type
 * ATTENDANCE, the only type the submission accepts as the caller's own (E-170058 otherwise), and
 * PUTs the bytes to the URL it hands back.
 *
 * The staged key is sent verbatim; the server promotes it into `attendance/` only once every guard
 * has passed, so a refused submission leaves nothing behind.
 */
class AttendanceEvidenceUploader(
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val uploadOkHttpClient: OkHttpClient
) {

    /** @param contentType the file's own type: a re-encoded photo is a JPEG, a document a PDF. */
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
