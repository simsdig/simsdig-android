package com.android.feature.jadwal.data.repository

import com.android.core.common.Resource
import com.android.feature.jadwal.data.mapper.ScheduleMappers
import com.android.feature.jadwal.data.remote.JadwalApiService
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.domain.repository.JadwalRepository
import retrofit2.HttpException
import java.io.IOException

class JadwalRepositoryImpl(
    private val apiService: JadwalApiService,
) : JadwalRepository {

    // The timetable rarely changes within a session, so cache it briefly to avoid refetching
    // every time the screen is reopened.
    private data class CacheEntry(val entries: List<ScheduleEntry>, val timestamp: Long)

    private var cache: CacheEntry? = null
    private val cacheValidityDuration = 5 * 60 * 1000L // 5 minutes

    override suspend fun getSchedules(forceRefresh: Boolean): Resource<List<ScheduleEntry>> {
        if (!forceRefresh) {
            cache?.takeIf { isFresh(it) }?.let { return Resource.Success(it.entries) }
        }

        return try {
            val response = retryWithBackoff { apiService.getSchedules() }

            if (!response.isSuccessful) {
                return Resource.Error(
                    JadwalErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(JadwalErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: JadwalErrors.UNEXPECTED_ERROR)
            }

            val entries = ScheduleMappers.toDomainList(body)
            cache = CacheEntry(entries, System.currentTimeMillis())

            Resource.Success(entries)
        } catch (e: IOException) {
            Resource.Error(JadwalErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(JadwalErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: JadwalErrors.UNEXPECTED_ERROR)
        }
    }

    private fun isFresh(entry: CacheEntry): Boolean =
        (System.currentTimeMillis() - entry.timestamp) < cacheValidityDuration
}
