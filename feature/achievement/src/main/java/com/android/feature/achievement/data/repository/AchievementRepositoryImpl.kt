package com.android.feature.achievement.data.repository

import com.android.core.common.Resource
import com.android.feature.achievement.data.mapper.AchievementMapper
import com.android.feature.achievement.data.remote.AchievementApiService
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.repository.AchievementRepository
import retrofit2.HttpException
import java.io.IOException

class AchievementRepositoryImpl(
    private val apiService: AchievementApiService,
) : AchievementRepository {

    private var cachedAchievements: List<Achievement>? = null
    private var cacheTimestamp: Long = 0
    private val cacheValidityDuration = 2 * 60 * 1000L // 2 minutes

    override suspend fun getMyAchievements(forceRefresh: Boolean): Resource<List<Achievement>> {
        if (!forceRefresh && isCacheValid()) {
            return Resource.Success(cachedAchievements!!)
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
            cachedAchievements = achievements
            cacheTimestamp = System.currentTimeMillis()

            Resource.Success(achievements)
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
                val msg = response.errorBody()?.string()
                return Resource.Error(AchievementErrors.httpErrorWithDetail(response.code(), msg))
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

    private fun isCacheValid(): Boolean {
        return cachedAchievements != null && (System.currentTimeMillis() - cacheTimestamp) < cacheValidityDuration
    }

    private fun invalidateCache() {
        cachedAchievements = null
        cacheTimestamp = 0
    }
}
