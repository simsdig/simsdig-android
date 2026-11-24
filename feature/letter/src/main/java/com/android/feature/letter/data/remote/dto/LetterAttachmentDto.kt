package com.android.feature.letter.data.remote.dto

import com.google.gson.annotations.SerializedName

data class LetterAttachmentDto(
    @field:SerializedName("type")
    val type: String? = null,

    @field:SerializedName("key")
    val key: String? = null,

    // The upload requirement of the letter type this file answers; null omits the key.
    @field:SerializedName("requirement")
    val requirement: String? = null
)
