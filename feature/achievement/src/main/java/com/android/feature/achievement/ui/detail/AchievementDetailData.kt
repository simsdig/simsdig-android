package com.android.feature.achievement.ui.detail

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.AchievementStatus

/**
 * One achievement as the detail screen renders it — everything already decoded and formatted, so
 * the stateless content has nothing left to decide.
 */
data class AchievementDetailData(
    val id: String,
    val name: String,
    val type: AchievementType,
    val level: AchievementLevel,
    val participantType: ParticipantType,
    val date: String,
    val organizer: String,
    /** Null when the server sent a rank this build cannot render; "Tanpa peringkat" for 0. */
    val rankLabel: String?,
    val isRankNone: Boolean,
    /**
     * Participant names, in the order the server stored them. Empty for a [ParticipantType.SCHOOL]
     * achievement, which has no participants at all — see [showsParticipants].
     */
    val memberNames: List<String>,
    val photoUrl: String?,
    val attachmentUrl: String?,
    val status: AchievementStatus,
    val rejectionNote: String?
) {

    /**
     * Whether to render the participant section at all.
     *
     * A school award has no winner to name, so the section is left out entirely rather than shown
     * empty or filled with a placeholder (AND-104). The same holds for a participant type this build
     * does not recognise, and for any row that arrives with an empty member list.
     */
    val showsParticipants: Boolean
        get() = participantType.hasParticipants && memberNames.isNotEmpty()
}
