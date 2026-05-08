package com.android.domain.repository

import com.android.domain.common.Resource
import com.android.domain.model.currentuser.LocationItem

interface LocationRepository {
    suspend fun getProvinces(): Resource<List<LocationItem>>
    suspend fun getRegencies(provinceCode: String): Resource<List<LocationItem>>
    suspend fun getDistricts(regencyCode: String): Resource<List<LocationItem>>
    suspend fun getVillages(districtCode: String): Resource<List<LocationItem>>
    suspend fun getCountries(): Resource<List<LocationItem>>
}
