package com.android.feature.achievement.ui.create

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType

data class AchievementCreateActions(
    val onUpdateParticipantType: (ParticipantType) -> Unit,
    val onUpdateMembers: (List<String>) -> Unit,
    val onUpdateType: (AchievementType) -> Unit,
    val onUpdateLevel: (AchievementLevel) -> Unit,
    val onUpdateName: (String) -> Unit,
    val onUpdateOrganizer: (String) -> Unit,
    val onUpdateRank: (String) -> Unit,
    val onUpdateNoRank: (Boolean) -> Unit,
    val onSelectDate: (String) -> Unit,
    val onRemovePhoto: () -> Unit,
    val onRemoveAttachment: () -> Unit,
    val onSubmit: () -> Unit,
    val onNavigateBack: () -> Unit,
)
