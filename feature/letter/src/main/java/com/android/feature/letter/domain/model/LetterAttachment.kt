package com.android.feature.letter.domain.model

data class LetterAttachment(
    val type: String,
    val key: String,
    /** The upload requirement of the letter type this file answers; null on an extra or an older file. */
    val requirement: String? = null,
) {
    companion object {
        const val TYPE_PHOTO = "PHOTO"
        const val TYPE_DOCUMENT = "DOCUMENT"

        fun typeFromMimeType(mimeType: String): String =
            if (mimeType.startsWith("image/")) TYPE_PHOTO else TYPE_DOCUMENT
    }
}
