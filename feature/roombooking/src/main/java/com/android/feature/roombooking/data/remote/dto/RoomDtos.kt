package com.android.feature.roombooking.data.remote.dto

import com.google.gson.annotations.SerializedName

data class RoomListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("meta") val meta: FacilityMetaDto? = null,
    @field:SerializedName("result") val result: List<RoomDto>? = null,
)

data class FacilityMetaDto(
    @field:SerializedName("page") val page: Int? = null,
    @field:SerializedName("limit") val limit: Int? = null,
    @field:SerializedName("total") val total: Int? = null,
)

data class RoomDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("buildingId") val buildingId: String? = null,
    @field:SerializedName("type") val type: String? = null,
    @field:SerializedName("code") val code: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("floor") val floor: Int? = null,
    @field:SerializedName("capacity") val capacity: Int? = null,
    @field:SerializedName("isBookable") val isBookable: Boolean? = null,
    @field:SerializedName("image") val image: String? = null,
    @field:SerializedName("building") val building: BuildingRefDto? = null,
)

data class BuildingRefDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
    @field:SerializedName("location") val location: LocationRefDto? = null,
)

data class LocationRefDto(
    @field:SerializedName("id") val id: String? = null,
    @field:SerializedName("name") val name: String? = null,
)
