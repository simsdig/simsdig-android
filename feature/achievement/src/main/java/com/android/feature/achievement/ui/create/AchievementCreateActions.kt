package com.android.feature.achievement.ui.create

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType

/**
 * Immutable holder of the public callbacks the stateless [AchievementCreateContent] invokes. Keeping
 * the (action-heavy) create form's lambdas in one previewable data class — instead of threading many
 * parameters — is the blueprint-recommended pattern for form screens (mirrors profile's
 * `EditProfileActions`). Each member maps 1:1 to a public function on [AchievementCreateViewModel].
 *
 * The file/photo picker launchers live in the stateful [AchievementCreateScreen], so the pick
 * triggers ([onPickPhoto] / [onPickAttachment]) are supplied to the content separately.
 */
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
