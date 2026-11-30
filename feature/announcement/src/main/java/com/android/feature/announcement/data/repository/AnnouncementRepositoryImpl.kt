package com.android.feature.announcement.data.repository

import com.android.core.common.Resource
import com.android.core.common.cache.SessionScopedCache
import com.android.core.common.error.ApiErrorEnvelope
import com.android.feature.announcement.data.mapper.AnnouncementMapper
import com.android.feature.announcement.data.remote.AnnouncementApiService
import com.android.feature.announcement.data.remote.dto.AnnouncementDetailResponse
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.model.AnnouncementDetail
import com.android.feature.announcement.domain.repository.AnnouncementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class AnnouncementRepositoryImpl(
    private val apiService: AnnouncementApiService
) : AnnouncementRepository {

    private val cachedAnnouncements =
        SessionScopedCache<String, List<Announcement>>(3 * 60 * 1000L)

    // A refresh drops every page, not just the one asked for: a new post on top pushes the rest down,
    // so a later page kept from before would miss the post that moved onto it.
    override fun getAnnouncements(
        page: Int,
        limit: Int,
        forceRefresh: Boolean,
    ): Flow<Resource<List<Announcement>>> = flow {
        val cacheKey = "$page-$limit"
        if (forceRefresh) cachedAnnouncements.clear()
        cachedAnnouncements.get(cacheKey)?.let { cached ->
            emit(Resource.Success(cached))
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
            cachedAnnouncements.put(cacheKey, result)
            emit(Resource.Success(result))
        } catch (e: IOException) {
            emit(Resource.Error(AnnouncementErrors.CONNECTION_ERROR))
        } catch (e: HttpException) {
            emit(Resource.Error(AnnouncementErrors.SERVER_ERROR))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: AnnouncementErrors.UNEXPECTED_ERROR))
        }
    }

    override fun getAnnouncementBySlug(slug: String): Flow<Resource<AnnouncementDetail>> =
        readDetail { apiService.getPostBySlug(slug) }

    override fun getAnnouncementById(postId: String): Flow<Resource<AnnouncementDetail>> =
        readDetail { apiService.getPostById(postId) }

    private fun readDetail(
        call: suspend () -> Response<AnnouncementDetailResponse>
    ): Flow<Resource<AnnouncementDetail>> = flow {
        emit(Resource.Loading())
        try {
            val response = call()
            if (!response.isSuccessful) {
                val raw = response.errorBody()?.string()
                emit(
                    Resource.Error(
                        AnnouncementErrors.httpErrorWithDetail(response.code(), raw),
                        code = ApiErrorEnvelope.parse(raw).code,
                    )
                )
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
