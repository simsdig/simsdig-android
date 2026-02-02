package com.android.coreapp.ui.screen.letter.create

import com.android.coreapp.ui.components.DropdownOption
import com.android.coreapp.ui.screen.letter.components.LetterType

// STATE
data class LetterCreateUiState(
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

sealed interface LetterCreateEvent {
    // Form Updates
    data class UpdateLetterType(val type: LetterType) : LetterCreateEvent
    data class UpdateTitle(val title: String) : LetterCreateEvent
    data class UpdateDescription(val description: String) : LetterCreateEvent
    data class UpdateCcList(val ccList: List<String>) : LetterCreateEvent
    data class UpdateAttachmentDescription(val description: String) : LetterCreateEvent
    data class UpdateIsPrinted(val isPrinted: Boolean) : LetterCreateEvent

    // Date/Time Selection Trigger
    data object ShowStartDatePicker : LetterCreateEvent
    data object ShowEndDatePicker : LetterCreateEvent
    data object ShowStartTimePicker : LetterCreateEvent
    data object ShowEndTimePicker : LetterCreateEvent

    // Date/Time Selection Confirm
    data class SelectStartDate(val date: String) : LetterCreateEvent
    data class SelectEndDate(val date: String) : LetterCreateEvent
    data class SelectStartTime(val time: String) : LetterCreateEvent
    data class SelectEndTime(val time: String) : LetterCreateEvent
    
    // Dialog Dismissals
    data object DismissDatePicker : LetterCreateEvent
    data object DismissTimePicker : LetterCreateEvent
    
    // File Handling
    data class PickAttachment(val file: ByteArray, val fileName: String, val mimeType: String) : LetterCreateEvent
    data object RemoveAttachment : LetterCreateEvent
    
    // Actions
    data class ValidationError(val message: String) : LetterCreateEvent
    data object SubmitLetter : LetterCreateEvent
    data object ClearError : LetterCreateEvent
    data object NavigateBack : LetterCreateEvent
}

// EFFECT
sealed interface LetterCreateEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : LetterCreateEffect
    data object NavigateBack : LetterCreateEffect
}
