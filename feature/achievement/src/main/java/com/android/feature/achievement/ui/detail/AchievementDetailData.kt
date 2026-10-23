package com.android.feature.achievement.ui.detail

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.AchievementStatus

data class AchievementDetailData(
    val id: String,
    val name: String,
    val type: AchievementType,
    val level: AchievementLevel,
    val participantType: ParticipantType,
    val date: String,
    val organizer: String,
    val rankLabel: String?,
    val isRankNone: Boolean,
    val memberNames: List<String>,
    val photoUrl: String?,
    val attachmentUrl: String?,
    val status: AchievementStatus,
    val rejectionNote: String?
) {

    val showsParticipants: Boolean
        get() = participantType.hasParticipants && memberNames.isNotEmpty()
}
