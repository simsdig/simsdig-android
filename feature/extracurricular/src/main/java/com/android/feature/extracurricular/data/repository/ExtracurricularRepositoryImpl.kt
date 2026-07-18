package com.android.feature.extracurricular.data.repository

import com.android.core.common.Resource
import com.android.feature.extracurricular.data.mapper.ExtracurricularMappers
import com.android.feature.extracurricular.data.remote.ExtracurricularApiService
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import retrofit2.HttpException
import java.io.IOException

class ExtracurricularRepositoryImpl(
    private val apiService: ExtracurricularApiService,
) : ExtracurricularRepository {

    private var cached: List<Extracurricular>? = null
    private var cacheTimestamp: Long = 0
    private val cacheValidityDuration = 2 * 60 * 1000L // 2 minutes

    override suspend fun getExtracurriculars(forceRefresh: Boolean): Resource<List<Extracurricular>> {
        if (!forceRefresh && isCacheValid()) {
            return Resource.Success(cached!!)
        }
        return try {
            val response = retryWithBackoff { apiService.getExtracurriculars() }

            if (!response.isSuccessful) {
                return Resource.Error(
                    ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
            }

            val items = ExtracurricularMappers.toDomainList(body)
            cached = items
            cacheTimestamp = System.currentTimeMillis()

            Resource.Success(items)
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getExtracurricularDetail(slug: String): Resource<ExtracurricularDetail> {
        return try {
            val response = retryWithBackoff { apiService.getExtracurricularDetail(slug) }

            if (!response.isSuccessful) {
                if (response.code() == 404) return Resource.Error(ExtracurricularErrors.NOT_FOUND)
                return Resource.Error(
                    ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }

            val body = response.body()
                ?: return Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
            }

            val dto = body.result
                ?: return Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)

            Resource.Success(ExtracurricularMappers.toDomain(dto))
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun join(id: String): Resource<JoinOutcome> {
        // No retry: POST must not be blindly re-sent (would risk duplicate submissions).
        return try {
            val response = apiService.join(id)
            when (response.code()) {
                200, 201 -> {
                    val status = MemberStatus.fromApiKey(response.body()?.result?.status)
                    Resource.Success(JoinOutcome.Applied(status))
                }
                409 -> Resource.Success(JoinOutcome.AlreadyApplied)
                401 -> Resource.Error(ExtracurricularErrors.SESSION_EXPIRED)
                404 -> Resource.Error(ExtracurricularErrors.NOT_FOUND)
                else -> Resource.Error(
                    ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getMembershipStatus(id: String, userId: String): Resource<MemberStatus?> {
        // Best-effort: the authenticated record may be forbidden for students (manager-only).
        return try {
            val response = apiService.getRecord(id)
            if (!response.isSuccessful) {
                return Resource.Error(
                    ExtracurricularErrors.httpErrorWithDetail(response.code(), response.errorBody()?.string())
                )
            }
            val body = response.body()
                ?: return Resource.Error(ExtracurricularErrors.EMPTY_RESPONSE)
            if (body.success != true) {
                return Resource.Error(body.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
            }
            val mine = body.result?.members?.firstOrNull { member ->
                member != null && (member.userId == userId || member.user?.id == userId)
            }
            Resource.Success(mine?.status?.let { MemberStatus.fromApiKey(it) })
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    private fun isCacheValid(): Boolean =
        cached != null && (System.currentTimeMillis() - cacheTimestamp) < cacheValidityDuration
}
