package com.android.feature.letter.data.remote.dto

import com.google.gson.annotations.SerializedName

data class PageMetaDto(
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("total") val total: Int? = null,
)
