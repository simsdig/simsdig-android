package com.android.feature.jadwal.data.remote.dto

import com.google.gson.annotations.SerializedName

data class AcademicPeriodListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<AcademicPeriodItemDto>? = null,
)

data class AcademicPeriodItemDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("isActive") val isActive: Boolean? = null,
)
