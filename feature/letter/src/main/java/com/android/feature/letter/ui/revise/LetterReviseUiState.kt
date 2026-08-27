package com.android.feature.letter.ui.revise

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.create.LetterApplicant
import com.android.feature.letter.ui.create.LetterFormErrors
import com.android.feature.letter.ui.create.LetterFormState

data class LetterReviseUiState(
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
    /** The locked first name in "Nama dalam Surat", read off the letter being revised. */
    val applicant: LetterApplicant? = null,

    val isStartDatePickerVisible: Boolean = false,
    val isEndDatePickerVisible: Boolean = false,
    val isStartTimePickerVisible: Boolean = false,
    val isEndTimePickerVisible: Boolean = false
)

sealed interface LetterReviseEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : LetterReviseEffect
    data object NavigateBack : LetterReviseEffect
}
