package com.android.data.source.remote.dto.response.base

import com.google.gson.annotations.SerializedName

data class Meta(
    @field:SerializedName("page")
    val page: Int? = null,

    @field:SerializedName("limit")
    val limit: Int? = null,

    @field:SerializedName("total")
    val total: Int? = null,

    @field:SerializedName("totalPages")
    val totalPages: Int? = null
)