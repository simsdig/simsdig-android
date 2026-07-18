package com.android.feature.achievement.data.remote

import com.android.feature.achievement.data.remote.dto.AchievementRequest
import com.android.feature.achievement.data.remote.dto.AchievementResponse
import com.android.feature.achievement.data.remote.dto.AchievementsResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AchievementApiService {

    @GET("api/achievements/me")
    suspend fun getMyAchievements(): Response<AchievementsResponse>

    @POST("api/achievements")
    suspend fun createAchievement(
        @Body request: AchievementRequest
    ): Response<AchievementResponse>
}
