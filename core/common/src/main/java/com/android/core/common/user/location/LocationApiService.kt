package com.android.core.common.user.location

import com.android.core.common.user.remote.dto.response.LocationDto
import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * The wilayah reference endpoints. Public data, shared by every surface that edits an address —
 * the self-service editor in `:feature:profile` and the admin form in `:feature:directory`.
 */
interface LocationApiService {
    @GET("api/provinces")
    suspend fun getProvinces(): LocationListResponse

    @GET("api/regencies")
    suspend fun getRegencies(@Query("provinceCode") provinceCode: String): LocationListResponse

    @GET("api/districts")
    suspend fun getDistricts(@Query("regencyCode") regencyCode: String): LocationListResponse

    @GET("api/villages")
    suspend fun getVillages(@Query("districtCode") districtCode: String): LocationListResponse

    @GET("api/countries")
    suspend fun getCountries(): LocationListResponse
}

data class LocationListResponse(
    @field:SerializedName("success") val success: Boolean? = null,
    @field:SerializedName("message") val message: String? = null,
    @field:SerializedName("result") val result: List<LocationDto>? = null,
    @field:SerializedName("errors") val errors: List<String?>? = null
)
