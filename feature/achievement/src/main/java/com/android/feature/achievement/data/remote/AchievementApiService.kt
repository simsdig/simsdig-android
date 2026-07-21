package com.android.feature.achievement.data.remote

import com.android.feature.achievement.data.remote.dto.AchievementRequest
import com.android.feature.achievement.data.remote.dto.AchievementResponse
import com.android.feature.achievement.data.remote.dto.AchievementsResponse
import com.android.feature.achievement.data.remote.dto.TeamMemberCandidatesResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface AchievementApiService {

    @GET("api/achievements/me")
    suspend fun getMyAchievements(): Response<AchievementsResponse>

    @POST("api/achievements")
    suspend fun createAchievement(
        @Body request: AchievementRequest
    ): Response<AchievementResponse>

    // See TeamMemberCandidatesResponse for why this hits the letters/recipients route.
    @GET("api/letters/recipients")
    suspend fun getTeamMemberCandidates(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 1000,
        @Query("search") search: String? = null
    ): Response<TeamMemberCandidatesResponse>
}
