package com.android.feature.achievement.domain.repository

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.model.UpdateAchievement

interface AchievementRepository {

    suspend fun getMyAchievements(forceRefresh: Boolean = false): Resource<List<Achievement>>

    // The school-wide list for a verifier; never cached, unlike /me.
    suspend fun getAchievements(status: String? = null): Resource<List<Achievement>>

    suspend fun getAchievement(achievementId: String): Resource<Achievement>

    suspend fun createAchievement(req: CreateAchievement): Resource<Achievement>

    suspend fun updateAchievement(req: UpdateAchievement): Resource<Achievement>

    suspend fun verifyAchievement(achievementId: String, approve: Boolean, note: String? = null): Resource<Achievement>

    suspend fun deleteAchievement(achievementId: String): Resource<Unit>

    suspend fun getTeamMemberCandidates(search: String? = null): Resource<List<TeamMemberCandidate>>
}
