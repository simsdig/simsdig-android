package com.android.coreapp.ui.screen.profile.edit

import android.graphics.Bitmap
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.model.currentuser.LocationLevel
import com.android.domain.model.currentuser.UserAddress
import com.android.domain.model.currentuser.UserProfile

enum class CountryPickerTarget {
    NATIONALITY,
    ADDRESS_COUNTRY
}

data class EditProfileUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSavingAll: Boolean = false,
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
    val tempFileName: String = "",

    val hasPendingChanges: Boolean = false,
    val isGuardianEnabled: Boolean = false,

    val selectedAddress: UserAddress? = null,
    val isLocationPickerVisible: Boolean = false,
    val activeLocationLevel: LocationLevel? = null,
    val locationSearchQuery: String = "",
    val availableProvinces: List<LocationItem> = emptyList(),
    val availableRegencies: List<LocationItem> = emptyList(),
    val availableDistricts: List<LocationItem> = emptyList(),
    val availableVillages: List<LocationItem> = emptyList(),
    val loadingLocationLevel: LocationLevel? = null,
    val locationError: String? = null,

    val selectedNationality: LocationItem? = null,
    val selectedAddressCountry: LocationItem? = null,
    val activeCountryPickerTarget: CountryPickerTarget = CountryPickerTarget.NATIONALITY,
    val isCountryPickerVisible: Boolean = false,
    val availableCountries: List<LocationItem> = emptyList(),
    val isLoadingCountries: Boolean = false,
    val countriesError: String? = null,
    val countriesSearchQuery: String = ""
) {
    val activeField: EditProfileField?
        get() = profileFields.find { it.id == activeFieldId }

    val persistedAddress: UserAddress?
        get() = when (val profile = currentUser?.profile) {
            is UserProfile.Student -> profile.address
            is UserProfile.Teacher -> profile.address
            is UserProfile.Staff -> profile.address
            else -> null
        }

    val isAddressDirty: Boolean
        get() {
            val persisted = persistedAddress
            val selected = selectedAddress
            return persisted?.province?.code != selected?.province?.code ||
                persisted?.regency?.code != selected?.regency?.code ||
                persisted?.district?.code != selected?.district?.code ||
                persisted?.village?.code != selected?.village?.code
        }

    val hasAnyPendingChanges: Boolean
        get() = hasPendingChanges || isAddressDirty
}

sealed interface EditProfileEvent {
    data object Refresh : EditProfileEvent
    data object SaveProfile : EditProfileEvent
    data object SaveAllChanges : EditProfileEvent
    data object DiscardAllChanges : EditProfileEvent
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

    data class OpenLocationPicker(val level: LocationLevel) : EditProfileEvent
    data object DismissLocationPicker : EditProfileEvent
    data class SearchLocation(val query: String) : EditProfileEvent
    data class SelectLocation(val level: LocationLevel, val item: LocationItem) : EditProfileEvent
    data class RetryLocationLoad(val level: LocationLevel) : EditProfileEvent

    data class OpenCountryPicker(val target: CountryPickerTarget) : EditProfileEvent
    data object DismissCountryPicker : EditProfileEvent
    data class SearchCountry(val query: String) : EditProfileEvent
    data class SelectCountry(val item: LocationItem) : EditProfileEvent
    data object RetryCountriesLoad : EditProfileEvent

    data object ClearActiveField : EditProfileEvent
    data class ClearLocation(val level: LocationLevel) : EditProfileEvent
    data object ToggleGuardian : EditProfileEvent
}

sealed interface EditProfileEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : EditProfileEffect
    data object NavigateBack : EditProfileEffect
}
