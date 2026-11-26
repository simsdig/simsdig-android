package com.android.feature.achievement.ui.create

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.DropdownOption

data class AchievementCreateUiState(
    val mode: AchievementFormMode = AchievementFormMode.Create,
    val isLoadingRecord: Boolean = false,
    val loadError: String? = null,
    val isSubmitting: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    val isLoadingMemberCandidates: Boolean = false,
    val formState: AchievementFormState = AchievementFormState(),
    val formErrors: AchievementFormErrors = AchievementFormErrors(),
    val holdsVerifyAchievement: Boolean = false,
    /** True when the editor is a member of the record, or the record is new; false when a verifier edits someone else's. */
    val hasImplicitSelf: Boolean = true,
    val memberCandidates: List<DropdownOption<String>> = emptyList(),
    val typeOptions: List<DropdownOption<AchievementType>> =
        AchievementType.entries.map { DropdownOption(it, it.label) },
    val levelOptions: List<DropdownOption<AchievementLevel>> =
        AchievementLevel.entries.map { DropdownOption(it, it.label) },
    val error: String? = null
) {

    val canRecordSchoolAchievement: Boolean get() = holdsVerifyAchievement

    val canClearAttachment: Boolean
        get() = !mode.isEdit || !formState.hasStoredAttachment || holdsVerifyAchievement

    val canClearPhoto: Boolean get() = !mode.isEdit

    val isPhotoRequired: Boolean get() = !mode.isEdit

    val participantTypeOptions: List<DropdownOption<ParticipantType>>
        get() = ParticipantType.selectable
            .filter { it != ParticipantType.SCHOOL || canRecordSchoolAchievement }
            .map { DropdownOption(it, it.label) }
}

sealed interface AchievementCreateEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : AchievementCreateEffect
    data object NavigateBack : AchievementCreateEffect
}
