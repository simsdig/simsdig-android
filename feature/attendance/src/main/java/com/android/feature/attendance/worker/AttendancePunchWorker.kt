package com.android.feature.attendance.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.local.AttendancePendingPunch
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.repository.AttendanceRepository
import com.android.feature.attendance.util.AttendancePhotoFileStore
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

/**
 * Replays queued day-attendance punches once the device is back online (enqueued with a
 * NETWORK_CONNECTED constraint by [AttendanceOfflineScheduler], survives process death). Each
 * entry keeps its original idempotency key, so a punch that actually landed server-side during a
 * prior partial attempt just returns the same record again instead of duplicating.
 */
class AttendancePunchWorker(
    context: Context,
    params: WorkerParameters,
    private val queueStore: AttendanceOfflineQueueStore,
    private val attendanceRepository: AttendanceRepository,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val photoFileStore: AttendancePhotoFileStore,
    private val uploadOkHttpClient: OkHttpClient
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val pending = queueStore.getAll()
        if (pending.isEmpty()) return Result.success()

        var allResolved = true
        for (entry in pending) {
            if (replay(entry)) {
                queueStore.remove(entry.clientRequestId)
            } else {
                allResolved = false
            }
        }
        return if (allResolved) Result.success() else Result.retry()
    }

    /** Returns true if this entry is resolved (either succeeded or was rejected for a non-connectivity reason) and can be dropped from the queue. */
    private suspend fun replay(entry: AttendancePendingPunch): Boolean {
        val photoKey = entry.localPhotoFilePath?.let { path ->
            val file = File(path)
            if (!file.exists()) null else uploadPhoto(file) ?: return false
        }

        val request = AttendancePunchRequest(
            slotId = entry.slotId,
            latitude = entry.latitude,
            longitude = entry.longitude,
            accuracyMeters = entry.accuracyMeters,
            photoKey = photoKey,
            reasonCode = entry.reasonCode,
            note = entry.note,
            clientRequestId = entry.clientRequestId
        )

        val result = if (entry.isCheckIn) {
            attendanceRepository.checkIn(request)
        } else {
            attendanceRepository.checkOut(request)
        }

        return when (result) {
            is Resource.Success -> {
                entry.localPhotoFilePath?.let(photoFileStore::delete)
                true
            }
            is Resource.Error -> {
                if (result.isOffline) {
                    false // still offline — leave queued, WorkManager will retry
                } else {
                    // Any other rejection (including a 409 meaning an earlier attempt already
                    // landed) is resolved — nothing further can be done by retrying blindly.
                    entry.localPhotoFilePath?.let(photoFileStore::delete)
                    true
                }
            }
            else -> false
        }
    }

    private suspend fun uploadPhoto(file: File): String? {
        val bytes = file.readBytes()
        val reqPresigned = CreatePresigned(
            fileName = file.name,
            fileSize = bytes.size.toLong(),
            type = "ATTENDANCE",
            fileType = "image/jpeg"
        )

        val presignedResource = createPresignedUrlUseCase(reqPresigned).first { it !is Resource.Loading }
        if (presignedResource !is Resource.Success) return null
        val presigned = presignedResource.data ?: return null
        val uploadUrl = presigned.uploadUrl ?: return null
        val key = presigned.key ?: return null

        val requestBody = bytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
        val putRequest = Request.Builder()
            .url(uploadUrl)
            .put(requestBody)
            .addHeader("Content-Type", "image/jpeg")
            .build()

        val uploadSucceeded = runCatching {
            uploadOkHttpClient.newCall(putRequest).execute().use { it.isSuccessful }
        }.getOrDefault(false)

        return if (uploadSucceeded) key else null
    }
}
