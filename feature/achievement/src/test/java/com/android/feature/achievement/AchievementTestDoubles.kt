package com.android.feature.achievement

import com.android.core.common.Resource
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.model.UpdateAchievement
import com.android.feature.achievement.domain.repository.AchievementRepository

const val SELF_ID = "user-self"

/**
 * Hand-written, following the `FakeJadwalRepository` precedent: what reached the repository is half
 * of what these tests assert, so the recorded calls matter as much as the answers.
 *
 * The other collaborators are mocked instead — `SessionRepository` and `UserRepository` carry two
 * dozen members between them and the form touches two.
 */
class FakeAchievementRepository : AchievementRepository {

    var detail: Resource<Achievement> = Resource.Success(Achievement(id = "ach-1"))
    var createResult: Resource<Achievement> = Resource.Success(Achievement(id = "ach-1"))
    var updateResult: Resource<Achievement> = Resource.Success(Achievement(id = "ach-1"))

    val created = mutableListOf<CreateAchievement>()
    val updated = mutableListOf<UpdateAchievement>()

    override suspend fun getMyAchievements(forceRefresh: Boolean): Resource<List<Achievement>> =
        Resource.Success(emptyList())

    override suspend fun getAchievement(achievementId: String): Resource<Achievement> = detail

    override suspend fun createAchievement(req: CreateAchievement): Resource<Achievement> {
        created += req
        return createResult
    }

    override suspend fun updateAchievement(req: UpdateAchievement): Resource<Achievement> {
        updated += req
        return updateResult
    }

    override suspend fun getTeamMemberCandidates(search: String?): Resource<List<TeamMemberCandidate>> =
        Resource.Success(emptyList())
}

fun currentUser(userId: String = SELF_ID) = CurrentUser(
    user = UserInfo(
        id = userId,
        name = "Fauzan",
        nickname = null,
        email = "fauzan@example.test",
        image = null,
        emailVerified = true,
        active = true,
        secondaryEmail = null,
        createdAt = null,
        updatedAt = null
    ),
    profile = UserProfile.General,
    type = UserType.STUDENT
)
