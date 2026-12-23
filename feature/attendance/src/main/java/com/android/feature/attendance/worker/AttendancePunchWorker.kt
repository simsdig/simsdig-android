package com.android.feature.attendance.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.android.core.common.Resource
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.attendance.data.local.AttendanceEvidenceStore
import com.android.feature.attendance.data.local.AttendanceFailedPunch
import com.android.feature.attendance.data.local.AttendanceFailedPunchStore
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.local.AttendancePendingPunch
import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.repository.AttendanceRepository
import com.android.feature.attendance.domain.usecase.ClockIntegrity
import com.android.feature.attendance.util.AttendancePhoto
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.DeviceClock
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.time.Instant
import java.time.ZoneId

class AttendancePunchWorker(
    context: Context,
    params: WorkerParameters,
    private val queueStore: AttendanceOfflineQueueStore,
    private val attendanceRepository: AttendanceRepository,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val photoFileStore: AttendancePhotoFileStore,
    private val evidenceStore: AttendanceEvidenceStore,
    private val failedPunchStore: AttendanceFailedPunchStore,
    private val notifier: AttendancePunchNotifier,
    private val uploadOkHttpClient: OkHttpClient,
    private val deviceClock: DeviceClock,
    private val scheduler: AttendanceOfflineScheduler
) : CoroutineWorker(context, params) {

    private companion object {
        const val TAG = "AttendancePunchWorker"
    }

    override suspend fun doWork(): Result {
        val attempted = mutableSetOf<String>()
        val waiting = mutableListOf<AttendancePendingPunch>()
        // Read again after each pass: a tap queued while this runs is left to it, not to a request behind it.
        while (true) {
            val pending = queueStore.getAll().filterNot { it.clientRequestId in attempted }
            if (pending.isEmpty()) break
            for (entry in pending) {
                attempted += entry.clientRequestId
                if (!isHeldBack(entry, waiting) && replay(entry)) {
                    queueStore.remove(entry.clientRequestId)
                } else {
                    waiting += entry
                }
            }
        }
        if (waiting.isEmpty()) return Result.success()
        if (runAttemptCount < AttendanceOfflineScheduler.MAX_BACKOFF_ATTEMPTS) return Result.retry()
        // Past this the backoff would outgrow the time a queued tap has left, so start over at a fixed delay.
        scheduler.scheduleCappedRetry()
        return Result.success()
    }

    /**
     * Core refuses a check-out for good until the day's check-in is stored, so it waits behind an earlier tap.
     * Only while that day lasts: after it Core takes neither, and a check-out still held would never be explained.
     */
    private suspend fun isHeldBack(entry: AttendancePendingPunch, waiting: List<AttendancePendingPunch>): Boolean {
        if (entry.isCheckIn || waiting.isEmpty()) return false
        val zone = schoolZone()
        fun dayOf(epochMillis: Long) = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

        val today = dayOf(deviceClock.read().wallMillis)
        return dayOf(entry.occurredAtEpochMillis) == today &&
            waiting.any { it.slotId == entry.slotId && dayOf(it.occurredAtEpochMillis) == today }
    }

    /** From the saved config, because [SchoolTimeZone] itself is empty when WorkManager starts the process. */
    private suspend fun schoolZone(): ZoneId =
        attendanceRepository.getSavedConfig()?.let { saved -> runCatching { ZoneId.of(saved.config.timeZone) }.getOrNull() }
            ?: SchoolTimeZone.FALLBACK

    private suspend fun replay(entry: AttendancePendingPunch): Boolean {
        val file = entry.localPhotoFilePath?.let(::File)?.takeIf { it.exists() }
        val photoKey = when (val staged = file?.let { stagePhoto(it) }) {
            null -> null // no photo on this entry
            is PhotoStaging.Staged -> staged.key
            // Unreachable, not refused: leave it for the next attempt.
            PhotoStaging.Unreachable -> return false
            // A refusal replays identically: send without the key and let the server answer, or the entry would stay queued forever.
            PhotoStaging.Refused -> null
        }

        val clockMovedSinceTap = entry.tapReading?.let { tap -> ClockIntegrity.hasMoved(tap, deviceClock.read()) } ?: false

        val request = AttendancePunchRequest(
            slotId = entry.slotId,
            latitude = entry.latitude,
            longitude = entry.longitude,
            accuracyMeters = entry.accuracyMeters,
            photoKey = photoKey,
            note = entry.note,
            clientRequestId = entry.clientRequestId,
            isOffline = true,
            occurredAt = Instant.ofEpochMilli(entry.occurredAtEpochMillis).toString(),
            isClockChanged = entry.isClockChanged || clockMovedSinceTap
        )

        val result = if (entry.isCheckIn) {
            attendanceRepository.checkIn(request)
        } else {
            attendanceRepository.checkOut(request)
        }

        return when (result) {
            is Resource.Success -> {
                // Only the record's own date is trusted here (no config, no school timezone); without it the photo would be orphaned.
                val date = result.data?.date?.takeIf { it.isNotBlank() }
                if (date != null) {
                    evidenceStore.save(
                        AttendancePunchEvidence(
                            date = date,
                            slotId = entry.slotId,
                            isCheckIn = entry.isCheckIn,
                            photoFilePath = file?.absolutePath,
                            note = entry.note,
                            recordedAtEpochMillis = entry.occurredAtEpochMillis
                        )
                    )
                } else {
                    entry.localPhotoFilePath?.let(photoFileStore::delete)
                }
                true
            }
            is Resource.Error -> {
                if (!result.isRefused || result.isUnauthorized) {
                    false
                } else {
                    Log.w(TAG, "Queued ${if (entry.isCheckIn) "check-in" else "check-out"} ${entry.clientRequestId} refused: ${result.message}")
                    recordFailure(entry, result.message)
                    true
                }
            }
            else -> false
        }
    }

    private suspend fun recordFailure(entry: AttendancePendingPunch, message: String?) {
        val failure = AttendanceFailedPunch(
            clientRequestId = entry.clientRequestId,
            slotId = entry.slotId,
            isCheckIn = entry.isCheckIn,
            note = entry.note,
            photoFilePath = entry.localPhotoFilePath,
            message = message,
            queuedAtEpochMillis = entry.queuedAtEpochMillis,
            failedAtEpochMillis = System.currentTimeMillis(),
            occurredAtEpochMillis = entry.occurredAtEpochMillis
        )
        failedPunchStore.add(failure)
        notifier.notifyFailure(failure)
    }

    private sealed interface PhotoStaging {
        data class Staged(val key: String) : PhotoStaging
        data object Unreachable : PhotoStaging
        data object Refused : PhotoStaging
    }

    private suspend fun stagePhoto(file: File): PhotoStaging {
        val bytes = runCatching { file.readBytes() }
            .getOrNull()
            ?.let(AttendancePhoto::prepareForUpload)
            ?: return PhotoStaging.Refused
        val reqPresigned = CreatePresigned(
            fileName = file.name,
            fileSize = bytes.size.toLong(),
            type = AttendancePhoto.PRESIGNED_TYPE,
            fileType = AttendancePhoto.MIME_TYPE
        )

        val presignedResource = createPresignedUrlUseCase(reqPresigned).first { it !is Resource.Loading }
        if (presignedResource is Resource.Error) {
            return if (presignedResource.isOffline) PhotoStaging.Unreachable else PhotoStaging.Refused
        }
        val presigned = (presignedResource as? Resource.Success)?.data ?: return PhotoStaging.Refused
        val uploadUrl = presigned.uploadUrl ?: return PhotoStaging.Refused
        val key = presigned.key ?: return PhotoStaging.Refused

        val requestBody = bytes.toRequestBody(AttendancePhoto.MIME_TYPE.toMediaTypeOrNull())
        val putRequest = Request.Builder()
            .url(uploadUrl)
            .put(requestBody)
            .addHeader("Content-Type", AttendancePhoto.MIME_TYPE)
            .build()

        // A failed PUT is usually the connection and the staged key stays valid for hours, so wait rather than fail.
        val uploadSucceeded = runCatching {
            uploadOkHttpClient.newCall(putRequest).execute().use { it.isSuccessful }
        }.getOrDefault(false)

        return if (uploadSucceeded) PhotoStaging.Staged(key) else PhotoStaging.Unreachable
    }
}
