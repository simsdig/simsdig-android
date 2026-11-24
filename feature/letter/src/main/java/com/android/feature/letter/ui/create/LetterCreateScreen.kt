package com.android.feature.letter.ui.create

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.SuccessToast
import com.android.feature.letter.ui.request.form.rememberFormUploadLaunchers
import com.android.feature.letter.ui.request.form.requestFormActions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterCreateScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterCreateViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var isToastError by remember { mutableStateOf(false) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LetterCreateEffect.ShowToast -> {
                    toastMessage = effect.message
                    isToastError = effect.isError
                }
                is LetterCreateEffect.NavigateBack -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set("refresh", true)
                    navController.popBackStack()
                }
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }

    BackHandler(enabled = uiState.step == CreateStep.FORM) { viewModel.onBack() }

    val launchers = rememberFormUploadLaunchers(
        remainingSlots = uiState.form.remainingSlots,
        onFiles = viewModel::onFilesPicked,
        onError = viewModel::showError,
    )
    val formActions = requestFormActions(viewModel.editor, viewModel::searchRecipients, launchers)

    Box(modifier = modifier.fillMaxSize()) {
        LetterCreateContent(
            uiState = uiState,
            formActions = formActions,
            onBack = viewModel::onBack,
            onSelectType = viewModel::selectType,
            onRetryTypes = viewModel::loadTypes,
            onSubmit = viewModel::submit,
        )

        SuccessToast(
            visible = toastMessage != null && !isToastError,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )

        ErrorToast(
            visible = toastMessage != null && isToastError,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}
