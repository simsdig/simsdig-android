package com.android.feature.extracurricular.data.repository

import com.android.core.common.Resource
import com.android.feature.extracurricular.data.mapper.ExtracurricularMappers
import com.android.feature.extracurricular.data.remote.ExtracurricularApiService
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularMembership
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.domain.repository.ExtracurricularRepository
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ExtracurricularRepositoryImpl(
    private val apiService: ExtracurricularApiService,
) : ExtracurricularRepository {

    private var cached: List<Extracurricular>? = null
    private var cacheTimestamp: Long = 0
    private var cachedMemberships: List<ExtracurricularMembership>? = null
    private var membershipCacheTimestamp: Long = 0
    private val cacheValidityDuration = 2 * 60 * 1000L // 2 minutes

    override suspend fun getExtracurriculars(forceRefresh: Boolean): Resource<List<Extracurricular>> {
        if (!forceRefresh && isCacheValid()) {
            return Resource.Success(cached!!)
        }
        return try {
            // The student catalogue first — it is the one that carries advisor + schedules.
            // A user who reached this screen without `submit:extracurricular` (an advisor, via
            // the derived access:extracurricular) is refused there, so fall back to the public
            // list rather than showing them an empty screen.
            val response = retryWithBackoff { apiService.getBrowse() }
                .orOnForbidden { retryWithBackoff { apiService.getPublicExtracurriculars() } }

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
            val response = retryWithBackoff { apiService.getBrowseDetail(slug) }
                .orOnForbidden { retryWithBackoff { apiService.getPublicDetail(slug) } }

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
            // Whatever the outcome, the membership list we hold is now stale.
            cachedMemberships = null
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

    /**
     * `GET api/extracurriculars/me` — the caller's own memberships. Gated on the same
     * `submit:extracurricular` a student needs to join, so this is readable by exactly the
     * users whose membership the UI has to show.
     */
    override suspend fun getMyMemberships(forceRefresh: Boolean): Resource<List<ExtracurricularMembership>> {
        if (!forceRefresh && isMembershipCacheValid()) {
            return Resource.Success(cachedMemberships!!)
        }
        return try {
            val response = retryWithBackoff { apiService.getMyMemberships() }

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

            val items = ExtracurricularMappers.toMembershipList(body)
            cachedMemberships = items
            membershipCacheTimestamp = System.currentTimeMillis()

            Resource.Success(items)
        } catch (e: IOException) {
            Resource.Error(ExtracurricularErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(ExtracurricularErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getMembershipStatus(id: String): Resource<ExtracurricularMembership?> =
        // Always fresh: the detail screen reads this right after a join, and a cached list
        // would still say "not a member".
        when (val result = getMyMemberships(forceRefresh = true)) {
            is Resource.Success -> Resource.Success(
                result.data.orEmpty().firstOrNull { it.extracurricularId == id }
            )
            else -> Resource.Error(result.message ?: ExtracurricularErrors.UNEXPECTED_ERROR)
        }

    private fun isCacheValid(): Boolean =
        cached != null && (System.currentTimeMillis() - cacheTimestamp) < cacheValidityDuration

    private fun isMembershipCacheValid(): Boolean =
        cachedMemberships != null &&
            (System.currentTimeMillis() - membershipCacheTimestamp) < cacheValidityDuration

    /**
     * Repeats the call against the public route when the authenticated one is refused. Only 403
     * is retried: a 401 means the session is gone and must surface as itself.
     */
    private suspend inline fun <T> Response<T>.orOnForbidden(fallback: () -> Response<T>): Response<T> =
        if (code() == 403) fallback() else this
}
