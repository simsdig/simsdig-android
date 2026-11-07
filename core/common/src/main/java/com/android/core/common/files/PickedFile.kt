package com.android.core.common.files

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.InputStream

sealed interface PickedFile {
    val name: String?
    val mimeType: String?

    class Read(override val name: String?, override val mimeType: String?, val bytes: ByteArray) : PickedFile

    class TooLarge(override val name: String?, override val mimeType: String?) : PickedFile

    class Unreadable(override val name: String?, override val mimeType: String?) : PickedFile
}

fun ContentResolver.readPickedFile(uri: Uri, maxBytes: Long): PickedFile {
    var name: String? = null
    var declaredSize: Long? = null
    runCatching {
        query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
            }
        }
    }
    val mimeType = runCatching { getType(uri) }.getOrNull()
    return readPickedFile(name, mimeType, declaredSize, maxBytes) { openInputStream(uri) }
}

internal fun readPickedFile(
    name: String?,
    mimeType: String?,
    declaredSize: Long?,
    maxBytes: Long,
    open: () -> InputStream?,
): PickedFile {
    if (declaredSize != null && declaredSize > maxBytes) return PickedFile.TooLarge(name, mimeType)
    val bytes = try {
        open()?.use { it.readAtMost(maxBytes) } ?: return PickedFile.Unreadable(name, mimeType)
    } catch (e: Exception) {
        return PickedFile.Unreadable(name, mimeType)
    }
    return if (bytes.size > maxBytes) PickedFile.TooLarge(name, mimeType) else PickedFile.Read(name, mimeType, bytes)
}

private fun InputStream.readAtMost(maxBytes: Long): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (total <= maxBytes) {
        val read = read(buffer)
        if (read < 0) break
        output.write(buffer, 0, read)
        total += read
    }
    return output.toByteArray()
}
