package com.android.feature.achievement.ui.create

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.DropdownOption

data class AchievementCreateUiState(
    val isSubmitting: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    val isLoadingMemberCandidates: Boolean = false,
    val formState: AchievementFormState = AchievementFormState(),
    val formErrors: AchievementFormErrors = AchievementFormErrors(),
    val participantTypeOptions: List<DropdownOption<ParticipantType>> =
        ParticipantType.entries.map { DropdownOption(it, it.label) },
    // Candidates for "Anggota Tim" (GROUP), excluding the current user — populated once on init.
    val memberCandidates: List<DropdownOption<String>> = emptyList(),
    val typeOptions: List<DropdownOption<AchievementType>> =
        AchievementType.entries.map { DropdownOption(it, it.label) },
    val levelOptions: List<DropdownOption<AchievementLevel>> =
        AchievementLevel.entries.map { DropdownOption(it, it.label) },
    val error: String? = null
)

sealed interface AchievementCreateEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : AchievementCreateEffect
    data object NavigateBack : AchievementCreateEffect
}
