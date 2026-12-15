package com.android.feature.letter.data.remote.dto

import com.google.gson.annotations.SerializedName

data class LetterEnvelope<T>(
    @field:SerializedName("result") val result: T? = null,
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: PageMetaDto? = null,
    @field:SerializedName("errors") val errors: List<Any?>? = null,
)

data class PersonDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)

data class LetterFileDto(
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("key") val key: String? = null,
)
