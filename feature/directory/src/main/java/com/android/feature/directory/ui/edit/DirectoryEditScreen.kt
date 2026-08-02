package com.android.feature.directory.ui.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel
import com.android.core.designsystem.components.toast.ToastManager
import com.android.feature.directory.domain.model.DirectoryKind
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

/**
 * The ViewModel's intents, bundled so [DirectoryEditContent] takes one parameter instead of
 * seventeen and stays previewable without a ViewModel.
 */
data class DirectoryEditActions(
    val onRetry: () -> Unit,
    val onSave: () -> Unit,
    val onSelectField: (String) -> Unit,
    val onUpdateFieldValue: (String) -> Unit,
    val onSaveField: () -> Unit,
    val onClearActiveField: () -> Unit,
    val onDismissSheet: () -> Unit,
    val onToggleGuardian: () -> Unit,
    val onOpenLocationPicker: (LocationLevel) -> Unit,
    val onDismissLocationPicker: () -> Unit,
    val onSearchLocation: (String) -> Unit,
    val onSelectLocation: (LocationLevel, LocationItem) -> Unit,
    val onClearLocation: (LocationLevel) -> Unit,
    val onRetryLocationLoad: (LocationLevel) -> Unit,
    val onSearchCountry: (String) -> Unit,
    val onSelectCountry: (LocationItem) -> Unit,
    val onDismissCountryPicker: () -> Unit,
    val onRetryCountriesLoad: () -> Unit,
)

@Composable
fun DirectoryEditScreen(
    navController: NavController,
    kind: DirectoryKind,
    profileId: String,
    userId: String,
    modifier: Modifier = Modifier,
    viewModel: DirectoryEditViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(kind, profileId, userId) {
        viewModel.load(kind = kind, profileId = profileId, userId = userId)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is DirectoryEditEffect.ShowToast ->
                    ToastManager.showToast(message = effect.message, type = effect.type)

                // Popping back is the whole "refresh the detail screen" story: the detail
                // ViewModel is listening to DirectoryChangeSignal and refetches on its own. The
                // success toast outlives the pop — GlobalToast is mounted at the app root, not here.
                DirectoryEditEffect.Saved -> navController.popBackStack()
            }
        }
    }

    val actions = remember(viewModel) {
        DirectoryEditActions(
            onRetry = viewModel::retry,
            onSave = viewModel::save,
            onSelectField = viewModel::selectField,
            onUpdateFieldValue = viewModel::updateFieldValue,
            onSaveField = viewModel::saveField,
            onClearActiveField = viewModel::clearActiveField,
            onDismissSheet = viewModel::dismissSheet,
            onToggleGuardian = viewModel::toggleGuardian,
            onOpenLocationPicker = viewModel::openLocationPicker,
            onDismissLocationPicker = viewModel::dismissLocationPicker,
            onSearchLocation = viewModel::searchLocation,
            onSelectLocation = viewModel::selectLocation,
            onClearLocation = viewModel::clearLocation,
            onRetryLocationLoad = viewModel::retryLocationLoad,
            onSearchCountry = viewModel::searchCountry,
            onSelectCountry = viewModel::selectCountry,
            onDismissCountryPicker = viewModel::dismissCountryPicker,
            onRetryCountriesLoad = viewModel::retryCountriesLoad,
        )
    }

    DirectoryEditContent(
        uiState = uiState,
        actions = actions,
        onBack = { navController.popBackStack() },
        modifier = modifier,
    )
}
