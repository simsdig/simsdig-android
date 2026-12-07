package com.android.core.common.user.location

import com.android.core.common.user.remote.dto.response.LocationListResponse
import retrofit2.http.GET
import retrofit2.http.Query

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
