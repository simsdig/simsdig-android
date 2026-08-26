package com.android.feature.achievement.domain.repository

import com.android.core.common.Resource
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.model.UpdateAchievement

interface AchievementRepository {

    suspend fun getMyAchievements(forceRefresh: Boolean = false): Resource<List<Achievement>>

    /** One achievement by id. Errors distinguish "not yours to read" from "does not exist". */
    suspend fun getAchievement(achievementId: String): Resource<Achievement>

    suspend fun createAchievement(req: CreateAchievement): Resource<Achievement>

    /**
     * A partial write. A refusal that names an input comes back in `Resource.Error.fieldErrors`, so
     * the form can put the server's own message under the field it belongs to instead of flattening
     * every 400/403 into one toast.
     */
    suspend fun updateAchievement(req: UpdateAchievement): Resource<Achievement>

    suspend fun getTeamMemberCandidates(search: String? = null): Resource<List<TeamMemberCandidate>>
}
