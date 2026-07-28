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
}
