package com.android.feature.achievement.domain.repository

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.CreateAchievement

interface AchievementRepository {

    suspend fun getMyAchievements(forceRefresh: Boolean = false): Resource<List<Achievement>>

    suspend fun createAchievement(req: CreateAchievement): Resource<Achievement>
}
