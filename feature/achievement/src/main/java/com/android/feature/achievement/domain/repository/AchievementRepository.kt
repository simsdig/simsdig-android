package com.android.feature.achievement.domain.repository

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate

interface AchievementRepository {

    suspend fun getMyAchievements(forceRefresh: Boolean = false): Resource<List<Achievement>>

    /** One achievement by id. Errors distinguish "not yours to read" from "does not exist". */
    suspend fun getAchievement(achievementId: String): Resource<Achievement>

    suspend fun createAchievement(req: CreateAchievement): Resource<Achievement>

    suspend fun getTeamMemberCandidates(search: String? = null): Resource<List<TeamMemberCandidate>>
}
