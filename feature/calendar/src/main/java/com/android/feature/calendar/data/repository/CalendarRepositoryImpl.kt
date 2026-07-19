package com.android.feature.calendar.data.repository

import com.android.core.common.Resource
import com.android.feature.calendar.data.mapper.CalendarMappers
import com.android.feature.calendar.data.remote.CalendarApiService
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.repository.CalendarRepository
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class CalendarRepositoryImpl(
    private val apiService: CalendarApiService,
) : CalendarRepository {

    // Per-range cache so paging back and forth between months doesn't refetch within a short window.
    private data class CacheEntry(val entries: List<CalendarEntry>, val timestamp: Long)

    private val cache = mutableMapOf<String, CacheEntry>()
    private val cacheValidityDuration = 2 * 60 * 1000L // 2 minutes

    override suspend fun getEntries(
        startDate: LocalDate,
        endDate: LocalDate,
        forceRefresh: Boolean,
    ): Resource<List<CalendarEntry>> {
        val start = startDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val end = endDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val key = "$start..$end"

        if (!forceRefresh) {
            cache[key]?.takeIf { isFresh(it) }?.let { return Resource.Success(it.entries) }
        }

        return try {
            val response = retryWithBackoff { apiService.getEntries(startDate = start, endDate = end) }

            if (!response.isSuccessful) {
                return Resource.Error(
                    CalendarErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(CalendarErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: CalendarErrors.UNEXPECTED_ERROR)
            }

            val entries = CalendarMappers.toDomainList(body)
            cache[key] = CacheEntry(entries, System.currentTimeMillis())

            Resource.Success(entries)
        } catch (e: IOException) {
            Resource.Error(CalendarErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(CalendarErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: CalendarErrors.UNEXPECTED_ERROR)
        }
    }

    private fun isFresh(entry: CacheEntry): Boolean =
        (System.currentTimeMillis() - entry.timestamp) < cacheValidityDuration
}
