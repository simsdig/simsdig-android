package com.android.feature.announcement.data.repository

import com.android.core.common.Resource
import com.android.feature.announcement.data.mapper.AnnouncementMapper
import com.android.feature.announcement.data.remote.AnnouncementApiService
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.model.AnnouncementDetail
import com.android.feature.announcement.domain.repository.AnnouncementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.HttpException
import java.io.IOException

class AnnouncementRepositoryImpl(
    private val apiService: AnnouncementApiService
) : AnnouncementRepository {

    private var cachedAnnouncements: Map<String, Pair<Long, List<Announcement>>> = emptyMap()
    private val cacheValidityDuration = 3 * 60 * 1000L // 3 minutes

    override fun getAnnouncements(page: Int, limit: Int): Flow<Resource<List<Announcement>>> = flow {
        val cacheKey = "$page-$limit"
        val cached = cachedAnnouncements[cacheKey]
        if (cached != null && (System.currentTimeMillis() - cached.first) < cacheValidityDuration) {
            emit(Resource.Success(cached.second))
            return@flow
        }

        emit(Resource.Loading())
        try {
            val response = apiService.getPosts(page = page, limit = limit)
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                emit(Resource.Error(AnnouncementErrors.httpErrorWithDetail(response.code(), msg)))
                return@flow
            }
            val body = response.body()
            if (body == null) {
                emit(Resource.Error(AnnouncementErrors.EMPTY_RESPONSE))
                return@flow
            }
            if (body.success != true) {
                emit(Resource.Error(body.message ?: AnnouncementErrors.UNEXPECTED_ERROR))
                return@flow
            }
            val result = AnnouncementMapper.toDomainList(body)
            cachedAnnouncements = cachedAnnouncements + (cacheKey to Pair(System.currentTimeMillis(), result))
            emit(Resource.Success(result))
        } catch (e: IOException) {
            emit(Resource.Error(AnnouncementErrors.CONNECTION_ERROR))
        } catch (e: HttpException) {
            emit(Resource.Error(AnnouncementErrors.SERVER_ERROR))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: AnnouncementErrors.UNEXPECTED_ERROR))
        }
    }

    override fun getAnnouncementBySlug(slug: String): Flow<Resource<AnnouncementDetail>> = flow {
        emit(Resource.Loading())
        try {
            val response = apiService.getPostBySlug(slug)
            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                emit(Resource.Error(AnnouncementErrors.httpErrorWithDetail(response.code(), msg)))
                return@flow
            }
            val body = response.body()
            if (body == null) {
                emit(Resource.Error(AnnouncementErrors.EMPTY_RESPONSE))
                return@flow
            }
            if (body.success != true) {
                emit(Resource.Error(body.message ?: AnnouncementErrors.UNEXPECTED_ERROR))
                return@flow
            }
            val detail = AnnouncementMapper.toDomain(body)
            if (detail == null) {
                emit(Resource.Error(AnnouncementErrors.PARSE_ERROR))
                return@flow
            }
            emit(Resource.Success(detail))
        } catch (e: IOException) {
            emit(Resource.Error(AnnouncementErrors.CONNECTION_ERROR))
        } catch (e: HttpException) {
            emit(Resource.Error(AnnouncementErrors.SERVER_ERROR))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: AnnouncementErrors.UNEXPECTED_ERROR))
        }
    }
}
