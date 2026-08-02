package com.android.feature.profile.ui.edit

import android.graphics.Bitmap
import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldSection
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserProfile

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
    val fieldErrors: Map<String, String> = emptyMap(),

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

sealed interface EditProfileEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : EditProfileEffect
    data object NavigateBack : EditProfileEffect
}
