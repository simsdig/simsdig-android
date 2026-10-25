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
                    navController.popBackStack()
                    navController.navigate(StudentCardRoutes.EXTERNAL_PROFILE_EDIT) {
                        launchSingleTop = true
                    }
                }

                is StudentCardEffect.CardSaved -> {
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
