package com.android.coreapp.ui.screen.profile.edit

import android.graphics.Bitmap
import com.android.domain.model.currentuser.CurrentUser

// STATE: Potret tampilan layar pada satu waktu
data class EditProfileUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isUploadingImage: Boolean = false,
    val currentUser: CurrentUser? = null,
    val profileFields: List<EditProfileField> = emptyList(),
    val fieldsBySection: Map<FieldSection, List<EditProfileField>> = emptyMap(),
    val error: String? = null,

    val activeFieldId: String? = null,
    val editingValue: String = "",
    val validationError: String? = null,

    val isSheetVisible: Boolean = false,
    val isDatePickerVisible: Boolean = false,
    val isCropDialogVisible: Boolean = false,

    val tempCropBitmap: Bitmap? = null,
    val tempFileName: String = ""
) {
    val activeField: EditProfileField? 
        get() = profileFields.find { it.id == activeFieldId }
}

// EVENT: Aksi yang dilakukan user (Input ke ViewModel)
sealed interface EditProfileEvent {
    data object Refresh : EditProfileEvent
    data object SaveProfile : EditProfileEvent
    data object Retry : EditProfileEvent
    
    data class SelectField(val fieldId: String) : EditProfileEvent
    data object DismissSheet : EditProfileEvent
    
    data class UpdateFieldValue(val value: String) : EditProfileEvent
    
    data object ShowDatePicker : EditProfileEvent
    data object DismissDatePicker : EditProfileEvent
    data class SelectDate(val date: String) : EditProfileEvent
    
    data class ImageReadyForCrop(val bitmap: Bitmap, val filename: String) : EditProfileEvent
    data class ImageCropped(val imageBytes: ByteArray, val filename: String) : EditProfileEvent
    data object DismissCropDialog : EditProfileEvent
    
    data object ClearToasts : EditProfileEvent
}

// EFFECT: Kejadian sekali jalan (Navigasi / Toast)
sealed interface EditProfileEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : EditProfileEffect
    data object NavigateBack : EditProfileEffect
}
