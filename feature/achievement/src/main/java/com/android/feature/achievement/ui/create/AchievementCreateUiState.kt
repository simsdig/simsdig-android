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
    /**
     * Whether this account holds `verify:achievement`, the grant Core requires to record a
     * school-level award — the server answers a submitter with `E-120007` (CR-732).
     */
    val canRecordSchoolAchievement: Boolean = false,
    // Candidates for "Anggota Tim" (GROUP), excluding the current user — populated once on init.
    val memberCandidates: List<DropdownOption<String>> = emptyList(),
    val typeOptions: List<DropdownOption<AchievementType>> =
        AchievementType.entries.map { DropdownOption(it, it.label) },
    val levelOptions: List<DropdownOption<AchievementLevel>> =
        AchievementLevel.entries.map { DropdownOption(it, it.label) },
    val error: String? = null
) {

    /**
     * The participant types this account may pick. "Sekolah" is dropped for anyone without
     * [canRecordSchoolAchievement] rather than shown and refused on submit — a school award has no
     * individual winner to file it, so offering it to a self-reporter only produces a 403.
     */
    val participantTypeOptions: List<DropdownOption<ParticipantType>>
        get() = ParticipantType.selectable
            .filter { it != ParticipantType.SCHOOL || canRecordSchoolAchievement }
            .map { DropdownOption(it, it.label) }
}

sealed interface AchievementCreateEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : AchievementCreateEffect
    data object NavigateBack : AchievementCreateEffect
}
