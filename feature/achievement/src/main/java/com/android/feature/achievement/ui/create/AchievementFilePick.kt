package com.android.feature.achievement.ui.create

import com.android.core.common.files.PickedFile

internal const val MAX_ACHIEVEMENT_FILE_BYTES: Long = 5L * 1024 * 1024

private val PHOTO_MIME_TYPES = listOf("image/jpeg", "image/png", "image/jpg")

private val ATTACHMENT_MIME_TYPES = listOf("application/pdf", "image/jpeg", "image/png", "image/jpg")

internal fun achievementPhotoRefusal(picked: PickedFile): String? = when {
    picked is PickedFile.Unreadable -> "Foto tidak bisa dibaca. Pastikan foto tersedia di perangkat, lalu coba lagi."
    picked.mimeType !in PHOTO_MIME_TYPES -> "Format foto tidak didukung (PNG/JPG)."
    picked !is PickedFile.Read || picked.bytes.size > MAX_ACHIEVEMENT_FILE_BYTES -> "Ukuran foto terlalu besar. Maksimal 5MB."
    else -> null
}

internal fun achievementAttachmentRefusal(picked: PickedFile): String? = when {
    picked is PickedFile.Unreadable -> "File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi."
    picked.mimeType !in ATTACHMENT_MIME_TYPES -> "Format file tidak didukung (PDF/PNG/JPG)."
    picked !is PickedFile.Read || picked.bytes.size > MAX_ACHIEVEMENT_FILE_BYTES -> "Ukuran file terlalu besar. Maksimal 5MB."
    else -> null
}
