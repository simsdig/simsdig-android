package com.android.core.common.user.location

import com.android.core.common.Resource
import com.android.core.common.user.model.LocationItem
import kotlinx.coroutines.delay
import java.io.IOException

internal object LocationErrors {
    const val UNEXPECTED_ERROR = "Terjadi kesalahan tidak terduga"
}

/**
 * Retries a suspend block with exponential backoff on IOException (network errors).
 * Non-network exceptions are thrown immediately without retry.
 */
internal suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 1000,
    factor: Double = 2.0,
    block: suspend () -> T
): T {
    var currentDelay = initialDelayMs
    repeat(times - 1) {
        try {
            return block()
        } catch (e: IOException) {
            delay(currentDelay)
            currentDelay = (currentDelay * factor).toLong()
        }
    }
    return block()
}

internal object LocationMapper {
    fun toDomain(dtoList: List<com.android.core.common.user.remote.dto.response.LocationDto>?): List<LocationItem> =
        dtoList.orEmpty().mapNotNull {
            val c = it.code ?: return@mapNotNull null
            val n = it.name ?: return@mapNotNull null
            LocationItem(code = c, name = n)
        }
}

/**
 * Wilayah data never changes within a session, so each level is memoised after its first fetch —
 * the address cascade re-opens the same picker often enough for this to matter.
 */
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
            Resource.Error(e.message ?: LocationErrors.UNEXPECTED_ERROR)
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
            Resource.Error(e.message ?: LocationErrors.UNEXPECTED_ERROR)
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
            Resource.Error(e.message ?: LocationErrors.UNEXPECTED_ERROR)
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
            Resource.Error(e.message ?: LocationErrors.UNEXPECTED_ERROR)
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
            Resource.Error(e.message ?: LocationErrors.UNEXPECTED_ERROR)
        }
    }
}
