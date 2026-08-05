package com.android.feature.attendance.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.android.core.common.Resource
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
import com.android.feature.attendance.util.AttendancePhoto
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
 *
 * A replay carries no timestamp of its own — the payload has no field for one — so the server
 * validates the window against *its* now, and a punch queued inside the window can be refused after
 * it closes. That refusal is a real outcome for the reader, not an implementation detail, so it is
 * recorded in [AttendanceFailedPunchStore] and announced through [AttendancePunchNotifier] instead
 * of being swallowed.
 */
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
        val file = entry.localPhotoFilePath?.let(::File)?.takeIf { it.exists() }
        val photoKey = when (val staged = file?.let { stagePhoto(it) }) {
            null -> null // no photo on this entry
            is PhotoStaging.Staged -> staged.key
            // Unreachable, not refused — the whole point of the queue. Leave it for the next attempt.
            PhotoStaging.Unreachable -> return false
            // Refused, and a refusal replays identically, so retrying forever would just pin this
            // entry in the queue for good. Let the punch go without the key and let the server
            // decide: if it owed evidence, the rejection below resolves the entry honestly.
            PhotoStaging.Refused -> null
        }

        val request = AttendancePunchRequest(
            slotId = entry.slotId,
            latitude = entry.latitude,
            longitude = entry.longitude,
            accuracyMeters = entry.accuracyMeters,
            photoKey = photoKey,
            // A departure carries no reason (CR-611), and the queue outlives the build that filled
            // it: an entry a previous version wrote with a reason on a check-out would now be refused
            // outright with E-170034 — a punch lost to a field the reader never has to think about.
            // Dropping it sends the punch the server will actually take; the note goes along
            // untouched, since a check-out may carry one.
            reasonCode = entry.reasonCode?.takeIf { entry.isCheckIn },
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
                // A punch that replayed from the queue leaves the same evidence a live one does, so
                // the screen shows the photo it held all along instead of dropping it on delivery.
                // The record's own `date` is the only date this worker can trust — it has no config
                // and so no school timezone; without one there is nowhere to file the photo, and
                // keeping it would just orphan a file the store would never prune.
                val date = result.data?.date?.takeIf { it.isNotBlank() }
                if (date != null) {
                    evidenceStore.save(
                        AttendancePunchEvidence(
                            date = date,
                            slotId = entry.slotId,
                            isCheckIn = entry.isCheckIn,
                            photoFilePath = file?.absolutePath,
                            note = entry.note,
                            // Whatever was actually sent, which for a departure is nothing.
                            reasonCode = request.reasonCode,
                            // No config here to turn the code into the school's own label; the card
                            // falls back to the record's reason for the check-in row.
                            reasonLabel = null,
                            recordedAtEpochMillis = entry.queuedAtEpochMillis
                        )
                    )
                } else {
                    entry.localPhotoFilePath?.let(photoFileStore::delete)
                }
                true
            }
            is Resource.Error -> {
                if (result.isOffline) {
                    false // still offline — leave queued, WorkManager will retry
                } else {
                    // Any other rejection is resolved as far as the queue is concerned — retrying
                    // blindly would reproduce it — but it is NOT resolved for the reader, who was
                    // told this punch would be sent automatically. The commonest case is exactly the
                    // one they can still act on: the window closed while they were offline, and a
                    // punch made now (or an izin filed with a guru) is the difference between a
                    // present day and an Alpa. So the entry is handed to the failure store with its
                    // photo intact — deleting it here is what made the whole event unprovable — and
                    // the tray is what actually reaches them, since this runs with the app closed.
                    recordFailure(entry, result.message)
                    true
                }
            }
            else -> false
        }
    }

    /**
     * Files a refused replay where the reader can find it: on the attendance screen, and — because
     * the app is closed while this runs — in the notification tray.
     *
     * The photo is not deleted here. It moves from the queue's ownership to the failure record's,
     * and is only removed once the failure has been acknowledged on screen.
     */
    private suspend fun recordFailure(entry: AttendancePendingPunch, message: String?) {
        val failure = AttendanceFailedPunch(
            clientRequestId = entry.clientRequestId,
            slotId = entry.slotId,
            isCheckIn = entry.isCheckIn,
            reasonCode = entry.reasonCode,
            note = entry.note,
            photoFilePath = entry.localPhotoFilePath,
            message = message,
            queuedAtEpochMillis = entry.queuedAtEpochMillis,
            failedAtEpochMillis = System.currentTimeMillis()
        )
        failedPunchStore.add(failure)
        notifier.notifyFailure(failure)
    }

    /**
     * Whether a queued photo made it to staging — and, when it didn't, whether waiting could ever
     * help. Collapsing both failures into one null is what let a permanently refused upload keep
     * this entry in the queue on an endless retry.
     */
    private sealed interface PhotoStaging {
        data class Staged(val key: String) : PhotoStaging
        data object Unreachable : PhotoStaging
        data object Refused : PhotoStaging
    }

    private suspend fun stagePhoto(file: File): PhotoStaging {
        // Downscaled again here, not only where it was captured: a punch queued by an older build
        // left a full-resolution frame on disk, and that file outlives the upgrade.
        // `prepareForUpload` is a size check and nothing more once the bytes already fit.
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

        // A failed PUT to S3 is treated as worth waiting on: unlike a refused presign it's usually
        // the connection, and the staged key stays valid for hours.
        val uploadSucceeded = runCatching {
            uploadOkHttpClient.newCall(putRequest).execute().use { it.isSuccessful }
        }.getOrDefault(false)

        return if (uploadSucceeded) PhotoStaging.Staged(key) else PhotoStaging.Unreachable
    }
}
