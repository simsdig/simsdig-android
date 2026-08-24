package com.android.feature.achievement.ui.create

import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.DropdownOption

data class AchievementCreateUiState(
    val mode: AchievementFormMode = AchievementFormMode.Create,
    /** True while an edit is fetching the record it is about to prefill. */
    val isLoadingRecord: Boolean = false,
    /**
     * Why the record could not be loaded for editing. Distinct from [error]: nothing is on screen
     * to correct, so the form renders the refusal instead of the fields.
     */
    val loadError: String? = null,
    val isSubmitting: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    val isLoadingMemberCandidates: Boolean = false,
    val formState: AchievementFormState = AchievementFormState(),
    val formErrors: AchievementFormErrors = AchievementFormErrors(),
    /**
     * Whether this account holds `verify:achievement`. Two separate server rules hang off this one
     * grant, so it is stored once and read through the two named properties below rather than
     * copied: recording a school-level award (`E-120007`, CR-732) and clearing a certificate
     * attachment (`E-120006`, CR-727).
     */
    val holdsVerifyAchievement: Boolean = false,
    // Candidates for "Anggota Tim" (GROUP), excluding the current user — populated once on init.
    val memberCandidates: List<DropdownOption<String>> = emptyList(),
    val typeOptions: List<DropdownOption<AchievementType>> =
        AchievementType.entries.map { DropdownOption(it, it.label) },
    val levelOptions: List<DropdownOption<AchievementLevel>> =
        AchievementLevel.entries.map { DropdownOption(it, it.label) },
    val error: String? = null
) {

    /** The grant Core requires to file a school-level award; a submitter gets `E-120007`. */
    val canRecordSchoolAchievement: Boolean get() = holdsVerifyAchievement

    /**
     * Whether to offer the certificate's remove control at all.
     *
     * The certificate is evidence: attaching and replacing stay open to anyone who may edit the
     * record, but wiping one the record already holds is a verifier's call, and Core refuses anyone
     * else with `E-120006` (CR-727). While creating there is nothing stored yet to protect — the
     * file is a staged upload the submitter has not filed — so the control stays available.
     */
    val canClearAttachment: Boolean
        get() = !mode.isEdit || !formState.hasStoredAttachment || holdsVerifyAchievement

    /**
     * Whether the documentation photo may be detached in this mode.
     *
     * Never on an edit: CR-727 made the photo permanent once set, and the server rejects the `null`
     * that would clear it. Before the record exists there is nothing to protect, so a submitter may
     * still swap out a file they just staged.
     */
    val canClearPhoto: Boolean get() = !mode.isEdit

    /**
     * Whether the photo is required to submit. Only while creating: an edit may legitimately be of
     * a row saved before the photo became mandatory, and blocking that would strand it (CR-727).
     */
    val isPhotoRequired: Boolean get() = !mode.isEdit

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
