package com.android.coreapp.ui.screen.letter.revise

import com.android.coreapp.ui.components.DropdownOption
import com.android.coreapp.ui.screen.letter.components.LetterType
import com.android.coreapp.ui.screen.letter.create.LetterFormErrors
import com.android.coreapp.ui.screen.letter.create.LetterFormState

// STATE
data class LetterReviseUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    val formState: LetterFormState = LetterFormState(),
    val formErrors: LetterFormErrors = LetterFormErrors(),
    val error: String? = null,
    val submitSuccess: Boolean = false,

    val letterTypeOptions: List<DropdownOption<LetterType>> = emptyList(),
    val studentOptions: List<DropdownOption<String>> = emptyList(),

    val isStartDatePickerVisible: Boolean = false,
    val isEndDatePickerVisible: Boolean = false,
    val isStartTimePickerVisible: Boolean = false,
    val isEndTimePickerVisible: Boolean = false
)

sealed interface LetterReviseEvent {
    // Init
    data class LoadLetter(val letterId: String) : LetterReviseEvent

    // Form Updates
    data class UpdateTitle(val title: String) : LetterReviseEvent
    data class UpdateDescription(val description: String) : LetterReviseEvent
    data class UpdateCcList(val ccList: List<String>) : LetterReviseEvent
    data class UpdateIsPrinted(val isPrinted: Boolean) : LetterReviseEvent

    // Date/Time Selection Trigger
    data object ShowStartDatePicker : LetterReviseEvent
    data object ShowEndDatePicker : LetterReviseEvent
    data object ShowStartTimePicker : LetterReviseEvent
    data object ShowEndTimePicker : LetterReviseEvent

    // Date/Time Selection Confirm
    data class SelectStartDate(val date: String) : LetterReviseEvent
    data class SelectEndDate(val date: String) : LetterReviseEvent
    data class SelectStartTime(val time: String) : LetterReviseEvent
    data class SelectEndTime(val time: String) : LetterReviseEvent
    
    // Dialog Dismissals
    data object DismissDatePicker : LetterReviseEvent
    data object DismissTimePicker : LetterReviseEvent
    
    // File Handling
    data class PickAttachment(val file: ByteArray, val fileName: String, val mimeType: String) : LetterReviseEvent
    data object RemoveAttachment : LetterReviseEvent
    
    // Actions
    data class ValidationError(val message: String) : LetterReviseEvent
    data object SubmitRevision : LetterReviseEvent
    data object ClearError : LetterReviseEvent
    data object NavigateBack : LetterReviseEvent
}

// EFFECT
sealed interface LetterReviseEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : LetterReviseEffect
    data object NavigateBack : LetterReviseEffect
}
