package com.android.feature.profile.data.remote

import com.android.feature.profile.data.remote.dto.LocationListResponse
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
