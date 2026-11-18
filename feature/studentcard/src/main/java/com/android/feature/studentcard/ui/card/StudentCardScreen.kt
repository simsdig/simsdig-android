package com.android.feature.studentcard.ui.card

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.files.rememberSaveLocationPicker
import com.android.core.designsystem.components.files.savesToPublicDownloads
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.studentcard.navigation.StudentCardRoutes
import com.android.feature.studentcard.util.StudentCardExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun StudentCardScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    val viewModel: StudentCardViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savePicker = rememberSaveLocationPicker()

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
                    val saved = if (effect.inDownloads) {
                        "Kartu pelajar tersimpan di folder Download"
                    } else {
                        "Kartu pelajar tersimpan"
                    }
                    ToastManager.showToast(
                        message = if (opened) saved else "$saved. Buka lewat aplikasi berkas.",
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
        onDownloadClick = onDownload@{
            // The ViewModel drops a second tap, so a picker opened for it would leave an empty file.
            if (uiState.isDownloading) return@onDownload
            val card = uiState.card
            if (!savesToPublicDownloads && card != null) {
                scope.launch {
                    val target = try {
                        savePicker.pick(card.fileName, card.mimeType)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        ToastManager.showToast(e.message ?: "Gagal menyimpan kartu pelajar", ToastType.ERROR)
                        null
                    } ?: return@launch
                    viewModel.onDownloadClick(context, target)
                }
            } else {
                viewModel.onDownloadClick(context)
            }
        },
        onFixProfileClick = viewModel::onFixProfileClick,
        onRetry = viewModel::onRetry,
        modifier = modifier,
    )
}
