package com.android.feature.studentcard.ui.card

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.studentcard.navigation.StudentCardRoutes
import com.android.feature.studentcard.util.StudentCardExporter
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

/**
 * Stateful half of the Kartu Pelajar screen: collects the state, runs the effects, and owns the one
 * thing the ViewModel cannot — handing the saved file to another app.
 */
@Composable
fun StudentCardScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    val viewModel: StudentCardViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is StudentCardEffect.NavigateBack ->
                    navController.popBackStack()

                is StudentCardEffect.NavigateToEditProfile -> {
                    // Leave first, rather than stacking the form on top of the card. The card is
                    // never cached and is only re-read when the screen is entered, so a card left
                    // underneath would still be showing the old list of missing fields when the
                    // student came back from filling them in.
                    navController.popBackStack()
                    navController.navigate(StudentCardRoutes.EXTERNAL_PROFILE_EDIT) {
                        launchSingleTop = true
                    }
                }

                is StudentCardEffect.CardSaved -> {
                    // The file is already in Downloads at this point, so a phone with no PDF reader
                    // is not a failure — it just means the student opens it from their file manager
                    // instead. Saying so beats an "opening failed" they cannot act on.
                    val opened = StudentCardExporter.open(context, effect.uri, effect.mimeType)
                    ToastManager.showToast(
                        message = if (opened) {
                            "Kartu pelajar tersimpan di folder Download"
                        } else {
                            "Kartu pelajar tersimpan di folder Download. Buka lewat aplikasi berkas."
                        },
                        type = ToastType.SUCCESS,
                    )
                }

                is StudentCardEffect.ShowToast ->
                    ToastManager.showToast(effect.message, ToastType.ERROR)
            }
        }
    }

    StudentCardContent(
        uiState = uiState,
        onBackClick = viewModel::onBackClick,
        onDownloadClick = { viewModel.onDownloadClick(context) },
        onFixProfileClick = viewModel::onFixProfileClick,
        onRetry = viewModel::onRetry,
        modifier = modifier,
    )
}
