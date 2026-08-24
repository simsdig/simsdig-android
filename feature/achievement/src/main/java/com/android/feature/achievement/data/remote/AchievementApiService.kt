package com.android.feature.achievement.data.remote

import com.android.feature.achievement.data.remote.dto.AchievementRequest
import com.android.feature.achievement.data.remote.dto.AchievementResponse
import com.android.feature.achievement.data.remote.dto.AchievementUpdateRequest
import com.android.feature.achievement.data.remote.dto.AchievementsResponse
import com.android.feature.achievement.data.remote.dto.TeamMemberCandidatesResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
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

    /**
     * One achievement with its members, the same row shape `/me` returns (CR-730).
     *
     * Admits a holder of `submit:achievement` or `verify:achievement` and refuses everyone else with
     * `E-100015`. Past that gate a verifier may read any row, while anyone else may read only a row
     * they participate in — which is `E-120009`, a **403 on a record that exists**, and is why the
     * caller has to tell the two refusals apart instead of showing "tidak ditemukan" for both.
     */
    @GET("api/achievements/{achievementId}")
    suspend fun getAchievement(
        @Path("achievementId") achievementId: String
    ): Response<AchievementResponse>

    @POST("api/achievements")
    suspend fun createAchievement(
        @Body request: AchievementRequest
    ): Response<AchievementResponse>

    /**
     * A partial write to one achievement, answering with the same detail row `GET` returns.
     *
     * Gated exactly like the read: `submit:achievement` or `verify:achievement` opens the route,
     * then only the reporter or a verifier may actually write (`E-120005`). Past that the refusals
     * worth telling apart are `E-120001` (a reporter editing an already-approved row), `E-120006`
     * (clearing the certificate without `verify:achievement`) and `E-120010` (a file key this
     * caller never staged) — see [AchievementErrors].
     */
    @PATCH("api/achievements/{achievementId}")
    suspend fun updateAchievement(
        @Path("achievementId") achievementId: String,
        @Body request: AchievementUpdateRequest
    ): Response<AchievementResponse>

    // See TeamMemberCandidatesResponse for why this hits the letters/recipients route.
    @GET("api/letters/recipients")
    suspend fun getTeamMemberCandidates(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = MAX_PAGE_LIMIT,
        @Query("search") search: String? = null
    ): Response<TeamMemberCandidatesResponse>
}
