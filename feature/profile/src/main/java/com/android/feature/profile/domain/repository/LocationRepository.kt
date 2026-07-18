package com.android.feature.profile.domain.repository

import com.android.core.common.Resource
import com.android.core.common.user.model.LocationItem

interface LocationRepository {
    suspend fun getProvinces(): Resource<List<LocationItem>>
    suspend fun getRegencies(provinceCode: String): Resource<List<LocationItem>>
    suspend fun getDistricts(regencyCode: String): Resource<List<LocationItem>>
    suspend fun getVillages(districtCode: String): Resource<List<LocationItem>>
    suspend fun getCountries(): Resource<List<LocationItem>>
}
