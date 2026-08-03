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

/**
 * Backend cap for `limit` on every paginated list route (`PaginationQuerySchema`); anything larger
 * is a 400. Sent explicitly wherever the whole list is needed, because the server default is `10`.
 */
private const val MAX_PAGE_LIMIT = 1000

interface AchievementApiService {

    // The screen filters by type/level/year in memory, so it needs every prestasi in one page.
    @GET("api/achievements/me")
    suspend fun getMyAchievements(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT
    ): Response<AchievementsResponse>

    @POST("api/achievements")
    suspend fun createAchievement(
        @Body request: AchievementRequest
    ): Response<AchievementResponse>

    // See TeamMemberCandidatesResponse for why this hits the letters/recipients route.
    @GET("api/letters/recipients")
    suspend fun getTeamMemberCandidates(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
        @Query("search") search: String? = null
    ): Response<TeamMemberCandidatesResponse>
}
