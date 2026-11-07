package com.android.feature.letter.ui.create

import com.android.core.common.files.PickedFile

internal const val MAX_LETTER_ATTACHMENT_BYTES: Long = 5L * 1024 * 1024

private val LETTER_ATTACHMENT_MIME_TYPES = listOf("application/pdf", "image/jpeg", "image/png", "image/jpg")

internal fun letterAttachmentRefusal(picked: PickedFile): String? = when {
    picked is PickedFile.Unreadable -> "File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi."
    picked.mimeType !in LETTER_ATTACHMENT_MIME_TYPES -> "Format file tidak didukung."
    picked !is PickedFile.Read || picked.bytes.size > MAX_LETTER_ATTACHMENT_BYTES -> "Ukuran file terlalu besar. Maksimal 5MB."
    else -> null
}
