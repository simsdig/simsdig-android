package com.android.feature.achievement.data.mapper

import com.android.feature.achievement.data.remote.dto.AchievementMemberDto
import com.android.feature.achievement.data.remote.dto.AchievementRequest
import com.android.feature.achievement.data.remote.dto.AchievementResponse
import com.android.feature.achievement.data.remote.dto.AchievementsResponse
import com.android.feature.achievement.data.remote.dto.ResultAchievement
import com.android.feature.achievement.data.remote.dto.TeamMemberCandidatesResponse
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.AchievementMember
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate

object AchievementMapper {

    // Domain to DTO (Request)
    fun toRequest(create: CreateAchievement): AchievementRequest {
        return AchievementRequest(
            participantType = create.participantType,
            members = create.memberIds,
            type = create.type,
            level = create.level,
            name = create.name,
            date = create.date,
            organizer = create.organizer,
            rank = create.rank,
            photoKey = create.photoKey,
            photoUrl = create.photoUrl,
            attachmentKey = create.attachmentKey,
            attachmentUrl = create.attachmentUrl
        )
    }

    // DTO to Domain (Response)
    fun toDomainList(response: AchievementsResponse): List<Achievement> {
        return response.result?.map { it.toAchievement() } ?: emptyList()
    }

    fun toDomain(response: AchievementResponse): Achievement? {
        return response.result?.toAchievement()
    }

    private fun ResultAchievement.toAchievement(): Achievement {
        return Achievement(
            id = id,
            name = name,
            participantType = participantType,
            members = members?.mapNotNull { it?.toMember() } ?: emptyList(),
            type = type,
            level = level,
            date = date,
            organizer = organizer,
            rank = rank,
            photoUrl = photoUrl,
            attachmentUrl = attachmentUrl,
            status = status,
            rejectionNote = rejectionNote
        )
    }

    /**
     * A member with no `user` payload is dropped rather than rendered nameless: the participant list
     * is the achievement's claim about who won, and a blank row makes a weaker claim than no row.
     */
    private fun AchievementMemberDto.toMember(): AchievementMember? {
        val account = user ?: return null
        val name = account.name?.takeIf { it.isNotBlank() } ?: return null
        return AchievementMember(id = account.id, name = name, imageUrl = account.image)
    }

    fun toTeamMemberCandidates(response: TeamMemberCandidatesResponse): List<TeamMemberCandidate> {
        return response.result?.mapNotNull { dto ->
            val id = dto?.id ?: return@mapNotNull null
            val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            TeamMemberCandidate(id = id, name = name, email = dto.email, image = dto.image)
        } ?: emptyList()
    }
}
