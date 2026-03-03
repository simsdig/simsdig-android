package com.android.data.repository

import com.android.data.mapper.AnnouncementMapper
import com.android.data.source.remote.retrofit.AnnouncementApiService
import com.android.data.utils.ErrorMessages
import com.android.domain.common.Resource
import com.android.domain.model.announcement.Announcement
import com.android.domain.repository.AnnouncementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.HttpException
import java.io.IOException

class AnnouncementRepositoryImpl(
    private val apiService: AnnouncementApiService
) : AnnouncementRepository {

    private var cachedAnnouncements: Map<String, Pair<Long, List<Announcement>>> = emptyMap()
    private val cacheValidityDuration = 3 * 60 * 1000L // 3 minutes

    override fun getAnnouncements(page: Int, perPage: Int, search: String?): Flow<Resource<List<Announcement>>> = flow {
        val cacheKey = "$page-$perPage-${search.orEmpty()}"
        val cached = cachedAnnouncements[cacheKey]
        if (cached != null && (System.currentTimeMillis() - cached.first) < cacheValidityDuration) {
            emit(Resource.Success(cached.second))
            return@flow
        }

        emit(Resource.Loading())
        try {
            val response = apiService.getAnnouncements(page = page, perPage = perPage, search = search)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    val result = AnnouncementMapper.toDomainList(body)
                    cachedAnnouncements = cachedAnnouncements + (cacheKey to Pair(System.currentTimeMillis(), result))
                    emit(Resource.Success(result))
                } else {
                    emit(Resource.Error(ErrorMessages.DATA_NOT_FOUND))
                }
            } else {
                emit(Resource.Error(ErrorMessages.httpError(response.code())))
            }
        } catch (e: IOException) {
            emit(Resource.Error(ErrorMessages.CONNECTION_ERROR))
        } catch (e: HttpException) {
            emit(Resource.Error(ErrorMessages.SERVER_ERROR))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR))
        }
    }

    override fun getAnnouncementById(id: Int): Flow<Resource<Announcement>> = flow {
        emit(Resource.Loading())
        try {
            val response = apiService.getAnnouncementById(id)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    emit(Resource.Success(AnnouncementMapper.toDomain(body)))
                } else {
                    emit(Resource.Error(ErrorMessages.DATA_NOT_FOUND))
                }
            } else {
                emit(Resource.Error(ErrorMessages.httpError(response.code())))
            }
        } catch (e: IOException) {
            emit(Resource.Error(ErrorMessages.CONNECTION_ERROR))
        } catch (e: HttpException) {
            emit(Resource.Error(ErrorMessages.SERVER_ERROR))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: ErrorMessages.UNEXPECTED_ERROR))
        }
    }
}
