package com.android.feature.violation.ui.create

import com.android.core.common.files.PickedFile
import com.android.feature.violation.domain.model.ViolationRules

internal fun violationPhotoRefusal(picked: PickedFile): String? = when {
    picked is PickedFile.Unreadable ->
        "Foto tidak bisa dibaca. Pastikan foto tersedia di perangkat, lalu coba lagi."
    picked.mimeType !in ViolationRules.ALLOWED_PHOTO_TYPES -> "Format foto tidak didukung (JPG, PNG, atau WebP)."
    picked !is PickedFile.Read || picked.bytes.size > ViolationRules.MAX_PHOTO_BYTES ->
        "Ukuran foto terlalu besar. Maksimal 10 MB."
    else -> null
}
