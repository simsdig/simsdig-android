package com.android.data.repository

import com.android.data.mapper.LocationMapper
import com.android.data.source.remote.retrofit.LocationApiService
import com.android.data.utils.ErrorMessages
import com.android.data.utils.retryWithBackoff
import com.android.domain.common.Resource
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.repository.LocationRepository

class LocationRepositoryImpl(
    private val apiService: LocationApiService
) : LocationRepository {

    private var cachedProvinces: List<LocationItem>? = null
    private var cachedCountries: List<LocationItem>? = null
    private val regencyCache = mutableMapOf<String, List<LocationItem>>()
    private val districtCache = mutableMapOf<String, List<LocationItem>>()
    private val villageCache = mutableMapOf<String, List<LocationItem>>()

    override suspend fun getProvinces(): Resource<List<LocationItem>> {
        cachedProvinces?.let { return Resource.Success(it) }
        return try {
            val response = retryWithBackoff { apiService.getProvinces() }
            val items = LocationMapper.toDomain(response.result)
            cachedProvinces = items
            Resource.Success(items)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getRegencies(provinceCode: String): Resource<List<LocationItem>> {
        regencyCache[provinceCode]?.let { return Resource.Success(it) }
        return try {
            val response = retryWithBackoff { apiService.getRegencies(provinceCode) }
            val items = LocationMapper.toDomain(response.result)
            regencyCache[provinceCode] = items
            Resource.Success(items)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getDistricts(regencyCode: String): Resource<List<LocationItem>> {
        districtCache[regencyCode]?.let { return Resource.Success(it) }
        return try {
            val response = retryWithBackoff { apiService.getDistricts(regencyCode) }
            val items = LocationMapper.toDomain(response.result)
            districtCache[regencyCode] = items
            Resource.Success(items)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getVillages(districtCode: String): Resource<List<LocationItem>> {
        villageCache[districtCode]?.let { return Resource.Success(it) }
        return try {
            val response = retryWithBackoff { apiService.getVillages(districtCode) }
            val items = LocationMapper.toDomain(response.result)
            villageCache[districtCode] = items
            Resource.Success(items)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getCountries(): Resource<List<LocationItem>> {
        cachedCountries?.let { return Resource.Success(it) }
        return try {
            val response = retryWithBackoff { apiService.getCountries() }
            val items = LocationMapper.toDomain(response.result)
            cachedCountries = items
            Resource.Success(items)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR)
        }
    }
}
