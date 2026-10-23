package com.android.feature.attendance.util

import android.content.Context
import java.io.File
import java.util.UUID

/** Durable, non-cache storage: a queued offline punch must hold the file itself, as presigned keys stage for only ~24h. */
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

    fun deleteUnreferenced(keep: Set<String>) {
        runCatching {
            directory.listFiles()?.forEach { file ->
                if (file.absolutePath !in keep) file.delete()
            }
        }
    }
}
