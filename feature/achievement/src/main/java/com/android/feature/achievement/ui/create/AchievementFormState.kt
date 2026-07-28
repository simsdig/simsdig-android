package com.android.feature.achievement.ui.create

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType

data class AchievementFormState(
    val participantType: ParticipantType? = null,
    /** Teammate user ids for a GROUP submission, NOT including the current (self) user. */
    val members: List<String> = emptyList(),
    val type: AchievementType? = null,
    val level: AchievementLevel? = null,
    val name: String = "",
    val organizer: String = "",
    val rank: String = "",
    /** Explicit "Tidak ada peringkat" toggle — when true, rank is submitted as 0 regardless of [rank]. */
    val noRank: Boolean = false,
    val date: String = "",
    val photoFileName: String = "",
    val photoKey: String? = null,
    val photoUrl: String? = null,
    val attachmentFileName: String = "",
    val attachmentKey: String? = null,
    val attachmentUrl: String? = null
)
