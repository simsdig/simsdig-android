package com.android.feature.achievement.data.repository

import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorEnvelope
import com.android.core.common.cache.SessionScopedValue
import com.android.feature.achievement.data.mapper.AchievementMapper
import com.android.feature.achievement.data.remote.AchievementApiService
import com.android.feature.achievement.data.remote.dto.AchievementVerifyRequest
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.model.UpdateAchievement
import com.android.feature.achievement.domain.repository.AchievementRepository
import retrofit2.HttpException
import java.io.IOException

class AchievementRepositoryImpl(
    private val apiService: AchievementApiService,
) : AchievementRepository {

    private val cachedAchievements = SessionScopedValue<List<Achievement>>(2 * 60 * 1000L)

    override suspend fun getMyAchievements(forceRefresh: Boolean): Resource<List<Achievement>> {
        if (!forceRefresh) {
            cachedAchievements.get()?.let { return Resource.Success(it) }
        }

        return try {
            val response = retryWithBackoff { apiService.getMyAchievements() }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(AchievementErrors.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(AchievementErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: AchievementErrors.UNEXPECTED_ERROR)
            }

            val achievements = AchievementMapper.toDomainList(body)
            cachedAchievements.put(achievements)

            Resource.Success(achievements)
        } catch (e: IOException) {
            Resource.Error(AchievementErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(AchievementErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: AchievementErrors.UNEXPECTED_ERROR)
        }
    }

    // Never cached: a moderator acts on this list and must see what the server holds now.
    override suspend fun getAchievements(status: String?): Resource<List<Achievement>> {
        return try {
            val response = retryWithBackoff { apiService.getAchievements(status = status) }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(AchievementErrors.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(AchievementErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: AchievementErrors.UNEXPECTED_ERROR)
            }

            Resource.Success(AchievementMapper.toDomainList(body))
        } catch (e: IOException) {
            Resource.Error(AchievementErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(AchievementErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: AchievementErrors.UNEXPECTED_ERROR)
        }
    }

    /**
     * Never served from [cachedAchievements]: that list is `/me`, which a verifier's detail read is
     * not scoped by, and a row opened from a notification may not be in it at all.
     */
    override suspend fun getAchievement(achievementId: String): Resource<Achievement> {
        return try {
            val response = retryWithBackoff { apiService.getAchievement(achievementId) }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(AchievementErrors.detailError(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(AchievementErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: AchievementErrors.UNEXPECTED_ERROR)
            }

            val achievement = AchievementMapper.toDomain(body)
                ?: return Resource.Error(AchievementErrors.PARSE_ERROR)

            Resource.Success(achievement)
        } catch (e: IOException) {
            Resource.Error(AchievementErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(AchievementErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: AchievementErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun createAchievement(req: CreateAchievement): Resource<Achievement> {
        return try {
            val request = AchievementMapper.toRequest(req)
            val response = apiService.createAchievement(request)

            if (!response.isSuccessful) {
                val envelope = ApiErrorEnvelope.parse(response.errorBody()?.string())
                return Resource.Error(
                    message = envelope.displayMessage(AchievementErrors.httpError(response.code())),
                    fieldErrors = envelope.toFieldErrors()
                )
            }

            val body = response.body()
                ?: return Resource.Error(AchievementErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: AchievementErrors.UNEXPECTED_ERROR)
            }

            val achievement = AchievementMapper.toDomain(body)
                ?: return Resource.Error(AchievementErrors.PARSE_ERROR)

            invalidateCache()
            Resource.Success(achievement)
        } catch (e: IOException) {
            Resource.Error(AchievementErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(AchievementErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: AchievementErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun getTeamMemberCandidates(search: String?): Resource<List<TeamMemberCandidate>> {
        return try {
            val response = retryWithBackoff { apiService.getTeamMemberCandidates(search = search) }

            if (!response.isSuccessful) {
                val msg = response.errorBody()?.string()
                return Resource.Error(AchievementErrors.httpErrorWithDetail(response.code(), msg))
            }

            val body = response.body()
                ?: return Resource.Error(AchievementErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: AchievementErrors.UNEXPECTED_ERROR)
            }

            Resource.Success(AchievementMapper.toTeamMemberCandidates(body))
        } catch (e: IOException) {
            Resource.Error(AchievementErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(AchievementErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: AchievementErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun updateAchievement(req: UpdateAchievement): Resource<Achievement> {
        return try {
            val request = AchievementMapper.toUpdateRequest(req)
            val response = apiService.updateAchievement(req.id, request)

            if (!response.isSuccessful) {
                val envelope = ApiErrorEnvelope.parse(response.errorBody()?.string())
                return Resource.Error(
                    message = envelope.displayMessage(AchievementErrors.httpError(response.code())),
                    fieldErrors = envelope.toFieldErrors()
                )
            }

            val body = response.body()
                ?: return Resource.Error(AchievementErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: AchievementErrors.UNEXPECTED_ERROR)
            }

            val achievement = AchievementMapper.toDomain(body)
                ?: return Resource.Error(AchievementErrors.PARSE_ERROR)

            invalidateCache()
            Resource.Success(achievement)
        } catch (e: IOException) {
            Resource.Error(AchievementErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(AchievementErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: AchievementErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun verifyAchievement(
        achievementId: String,
        approve: Boolean,
        note: String?
    ): Resource<Achievement> {
        return try {
            val request = AchievementVerifyRequest(
                status = if (approve) "APPROVED" else "REJECTED",
                note = note
            )
            val response = apiService.verifyAchievement(achievementId, request)

            if (!response.isSuccessful) {
                val envelope = ApiErrorEnvelope.parse(response.errorBody()?.string())
                return Resource.Error(
                    message = envelope.displayMessage(AchievementErrors.httpError(response.code())),
                    fieldErrors = envelope.toFieldErrors(),
                    code = AchievementErrors.actionCode(response.code(), envelope)
                )
            }

            val body = response.body()
                ?: return Resource.Error(AchievementErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: AchievementErrors.UNEXPECTED_ERROR)
            }

            val achievement = AchievementMapper.toDomain(body)
                ?: return Resource.Error(AchievementErrors.PARSE_ERROR)

            invalidateCache()
            Resource.Success(achievement)
        } catch (e: IOException) {
            Resource.Error(AchievementErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(AchievementErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: AchievementErrors.UNEXPECTED_ERROR)
        }
    }

    override suspend fun deleteAchievement(achievementId: String): Resource<Unit> {
        return try {
            val response = apiService.deleteAchievement(achievementId)

            if (!response.isSuccessful) {
                val envelope = ApiErrorEnvelope.parse(response.errorBody()?.string())
                return Resource.Error(
                    message = envelope.displayMessage(AchievementErrors.httpError(response.code())),
                    fieldErrors = envelope.toFieldErrors(),
                    code = AchievementErrors.actionCode(response.code(), envelope)
                )
            }

            val body = response.body()
                ?: return Resource.Error(AchievementErrors.EMPTY_RESPONSE)

            if (body.success != true) {
                return Resource.Error(body.message ?: AchievementErrors.UNEXPECTED_ERROR)
            }

            invalidateCache()
            Resource.Success(Unit)
        } catch (e: IOException) {
            Resource.Error(AchievementErrors.CONNECTION_ERROR)
        } catch (e: HttpException) {
            Resource.Error(AchievementErrors.SERVER_ERROR)
        } catch (e: Exception) {
            Resource.Error(e.message ?: AchievementErrors.UNEXPECTED_ERROR)
        }
    }

    private fun invalidateCache() {
        cachedAchievements.clear()
    }
}
