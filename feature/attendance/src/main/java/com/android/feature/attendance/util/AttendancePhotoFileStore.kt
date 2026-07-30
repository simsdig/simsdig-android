package com.android.feature.attendance.util

import android.content.Context
import java.io.File
import java.util.UUID

/**
 * Durable (non-cache) storage for a captured attendance photo while it's pending upload. Used
 * for the offline punch queue: a check-in made in airplane mode must hold the local photo file
 * itself, not an upload key — presigned keys stage for only ~24h, so the file has to survive
 * until connectivity actually returns and the replay worker uploads it fresh.
 */
class AttendancePhotoFileStore(private val context: Context) {

    private val directory: File
        get() = File(context.filesDir, "attendance_pending_photos").apply { mkdirs() }

    fun save(bytes: ByteArray): String {
        val file = File(directory, "${UUID.randomUUID()}.jpg")
        file.writeBytes(bytes)
        return file.absolutePath
    }

    fun delete(path: String) {
        runCatching { File(path).delete() }
    }

    /**
     * Deletes every stored photo nothing points at any more.
     *
     * A successful punch used to drop its `localPhotoFilePath` from the ViewModel's state without
     * deleting the file, so this folder grew by one full-resolution JPEG per punch and never
     * shrank — only the offline-queue replay path ever cleaned up after itself. [keep] is the union
     * of what still has an owner (queued punches, today's evidence, the capture in hand); anything
     * else is unreachable by definition, because a path is only ever reachable through one of them.
     */
    fun deleteUnreferenced(keep: Set<String>) {
        runCatching {
            directory.listFiles()?.forEach { file ->
                if (file.absolutePath !in keep) file.delete()
            }
        }
    }
}
