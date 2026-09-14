package com.android.feature.letter.ui.create

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.ui.components.DropdownOption

data class LetterCreateUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    val formState: LetterFormState = LetterFormState(),
    val formErrors: LetterFormErrors = LetterFormErrors(),
    val error: String? = null,
    val submitSuccess: Boolean = false,

    val letterTypeOptions: List<DropdownOption<LetterType>> = emptyList(),
    /** Everyone the applicant may name, the applicant themselves already removed. */
    val studentOptions: List<DropdownOption<String>> = emptyList(),
    /** The locked first name in "Nama dalam Surat"; null only while the session read is in flight. */
    val applicant: LetterApplicant? = null,

    val isStartDatePickerVisible: Boolean = false,
    val isEndDatePickerVisible: Boolean = false,
    val isStartTimePickerVisible: Boolean = false,
    val isEndTimePickerVisible: Boolean = false
)

sealed interface LetterCreateEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : LetterCreateEffect
    data object NavigateBack : LetterCreateEffect
}
