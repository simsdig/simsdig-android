package com.android.feature.achievement.data.mapper

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.feature.achievement.data.remote.dto.AchievementMemberDto
import com.android.feature.achievement.data.remote.dto.AchievementRequest
import com.android.feature.achievement.data.remote.dto.AchievementResponse
import com.android.feature.achievement.data.remote.dto.AchievementUpdateRequest
import com.android.feature.achievement.data.remote.dto.AchievementsResponse
import com.android.feature.achievement.data.remote.dto.ResultAchievement
import com.android.feature.achievement.data.remote.dto.TeamMemberCandidatesResponse
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.AchievementMember
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.model.UpdateAchievement

object AchievementMapper {

    /**
     * The submission form's body. Only the file keys travel — `photoUrl` and `attachmentUrl` left
     * the write schema in CR-745, and the response derives both from the stored key.
     */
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
            attachmentKey = create.attachmentKey
        )
    }

    /**
     * The edit form's body. A domain `null` becomes an absent key — Gson drops it — which is the
     * server's "leave this column alone", so an edit only ever names what it changes.
     */
    fun toUpdateRequest(update: UpdateAchievement): AchievementUpdateRequest {
        return AchievementUpdateRequest(
            participantType = update.participantType,
            members = update.memberIds,
            type = update.type,
            level = update.level,
            name = update.name,
            date = update.date,
            organizer = update.organizer,
            rank = update.rank,
            photoKey = update.photoKey,
            attachmentKey = when (val edit = update.attachmentKey) {
                is UpdateAchievement.AttachmentEdit.Unchanged -> Patchable.Unset
                is UpdateAchievement.AttachmentEdit.Clear -> Patchable.Null
                is UpdateAchievement.AttachmentEdit.Set -> Patchable.Value(edit.key)
            }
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
            photoKey = photoKey,
            attachmentUrl = attachmentUrl,
            attachmentKey = attachmentKey,
            submittedById = submittedById,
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
