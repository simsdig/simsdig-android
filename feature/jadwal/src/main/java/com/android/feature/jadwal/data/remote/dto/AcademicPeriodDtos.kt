package com.android.feature.jadwal.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Standard SIMSDIG envelope for `GET api/academic-periods`. */
data class AcademicPeriodListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<AcademicPeriodItemDto>? = null,
)

/**
 * One academic period. Only the fields the timetable needs are declared — the route also returns
 * `academicYear`, `semester` and the date range, none of which the schedule query uses.
 */
data class AcademicPeriodItemDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("isActive") val isActive: Boolean? = null,
)
