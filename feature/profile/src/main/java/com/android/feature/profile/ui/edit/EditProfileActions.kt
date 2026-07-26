package com.android.feature.profile.ui.edit

import android.graphics.Bitmap
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel

/**
 * Immutable holder of the public callbacks the stateless [EditProfileContent] invokes. Keeping the
 * (action-heavy) edit form's lambdas in one previewable data class — instead of threading ~20
 * parameters — is the blueprint-recommended pattern for form screens. Each member maps 1:1 to a
 * public function on [EditProfileViewModel].
 */
data class EditProfileActions(
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onSelectField: (String) -> Unit,
    val onUpdateFieldValue: (String) -> Unit,
    val onSaveField: () -> Unit,
    val onSaveAllChanges: () -> Unit,
    val onDiscardAllChanges: () -> Unit,
    val onDismissSheet: () -> Unit,
    val onShowDatePicker: () -> Unit,
    val onClearActiveField: () -> Unit,
    val onToggleGuardian: () -> Unit,
    val onSearchLocation: (String) -> Unit,
    val onSelectLocation: (LocationLevel, LocationItem) -> Unit,
    val onOpenLocationPicker: (LocationLevel) -> Unit,
    val onClearLocation: (LocationLevel) -> Unit,
    val onDismissLocationPicker: () -> Unit,
    val onRetryLocationLoad: (LocationLevel) -> Unit,
    val onSearchCountry: (String) -> Unit,
    val onSelectCountry: (LocationItem) -> Unit,
    val onDismissCountryPicker: () -> Unit,
    val onRetryCountriesLoad: () -> Unit,
    val onDismissCropDialog: () -> Unit,
    val onImageCropped: (Bitmap, String) -> Unit,
)
