package com.android.feature.directory.ui.edit

import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldSection
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.UserAddress
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryUserDetail

/** Which of the two country pickers the bottom sheet is currently serving. */
enum class DirectoryCountryTarget { NATIONALITY, ADDRESS_COUNTRY }

data class DirectoryEditUiState(
    val kind: DirectoryKind = DirectoryKind.STUDENT,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val detail: DirectoryUserDetail? = null,
    val error: String? = null,

    val fields: List<EditProfileField> = emptyList(),
    val fieldsBySection: Map<FieldSection, List<EditProfileField>> = emptyMap(),
    /**
     * The field values as first built from the loaded record. Everything the request assembly does
     * is a comparison against this map — without it a "partial edit" would be indistinguishable
     * from a full rewrite.
     */
    val baseline: Map<String, String> = emptyMap(),
    /** Server-side rejections, keyed by field id. Cleared for a field as soon as it is re-edited. */
    val fieldErrors: Map<String, String> = emptyMap(),

    val activeFieldId: String? = null,
    val editingValue: String = "",
    val validationError: String? = null,
    val sheetVisible: Boolean = false,

    val address: UserAddress? = null,
    val addressBaseline: UserAddress? = null,
    val locationPickerVisible: Boolean = false,
    val activeLocationLevel: LocationLevel? = null,
    val locationQuery: String = "",
    val provinces: List<LocationItem> = emptyList(),
    val regencies: List<LocationItem> = emptyList(),
    val districts: List<LocationItem> = emptyList(),
    val villages: List<LocationItem> = emptyList(),
    val loadingLocationLevel: LocationLevel? = null,
    val locationError: String? = null,

    val nationality: LocationItem? = null,
    /**
     * The ISO code the record arrived with, kept apart from [nationality] because the latter is
     * null until the country list resolves it — and a save must not read that resolution as an edit.
     */
    val nationalityBaselineCode: String? = null,
    val addressCountry: LocationItem? = null,
    val countryTarget: DirectoryCountryTarget = DirectoryCountryTarget.NATIONALITY,
    val countryPickerVisible: Boolean = false,
    val countries: List<LocationItem> = emptyList(),
    val loadingCountries: Boolean = false,
    val countriesError: String? = null,
    val countryQuery: String = "",

    /** Null for guru/tendik: their record has no wali block to switch on. */
    val guardianEnabled: Boolean? = null,
    val guardianBaseline: Boolean? = null,

    /**
     * False strips the KPS/KIP/PIP group of its inputs — Core's `stripKpsKipPipFields` drops those
     * keys from a request raised without `manage:all`, so an operator editing them would be told
     * the save succeeded and see nothing change.
     */
    val canManageAll: Boolean = false,

    val hasChanges: Boolean = false,
) {
    val activeField: EditProfileField? get() = fields.firstOrNull { it.id == activeFieldId }

    val addressDirty: Boolean
        get() = addressBaseline?.province?.code != address?.province?.code ||
            addressBaseline?.regency?.code != address?.regency?.code ||
            addressBaseline?.district?.code != address?.district?.code ||
            addressBaseline?.village?.code != address?.village?.code ||
            addressBaseline?.country?.code != (addressCountry ?: address?.country)?.code

    val showError: Boolean get() = !loading && error != null && detail == null
}

sealed interface DirectoryEditEffect {
    /**
     * [type] rides along rather than being inferred at the screen: a save that succeeded and one
     * that was rejected must not both arrive as the same blue INFO bar, and only the ViewModel
     * knows which happened.
     */
    data class ShowToast(
        val message: String,
        val type: ToastType = ToastType.INFO,
    ) : DirectoryEditEffect

    data object Saved : DirectoryEditEffect
}
