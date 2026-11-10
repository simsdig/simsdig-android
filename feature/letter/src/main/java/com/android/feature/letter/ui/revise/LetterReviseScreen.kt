package com.android.feature.letter.ui.revise

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.common.files.readPickedFile
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.SuccessToast
import com.android.feature.letter.ui.create.MAX_LETTER_ATTACHMENT_BYTES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterReviseScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterReviseViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var isToastError by remember { mutableStateOf(false) }

    LaunchedEffect(key1 = Unit) {
        val letterId = navController.currentBackStackEntry?.arguments?.getString("letterId")
        if (letterId != null) {
            viewModel.loadLetter(letterId)
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LetterReviseEffect.ShowToast -> {
                    toastMessage = effect.message
                    isToastError = effect.isError
                }
                is LetterReviseEffect.NavigateBack -> {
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

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                viewModel.pickAttachment(context.contentResolver.readPickedFile(it, MAX_LETTER_ATTACHMENT_BYTES))
            }
        }
    }

    val actions = remember(viewModel) {
        LetterReviseActions(
            onUpdateTitle = viewModel::updateTitle,
            onUpdateDescription = viewModel::updateDescription,
            onUpdateCcList = viewModel::updateCcList,
            onSearchRecipients = viewModel::searchRecipients,
            onUpdateIsPrinted = viewModel::updateIsPrinted,
            onSelectStartDate = viewModel::selectStartDate,
            onSelectEndDate = viewModel::selectEndDate,
            onSelectStartTime = viewModel::selectStartTime,
            onSelectEndTime = viewModel::selectEndTime,
            onRemoveAttachment = viewModel::removeAttachment,
            onSubmit = viewModel::submit,
            onNavigateBack = viewModel::navigateBack,
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        LetterReviseContent(
            uiState = uiState,
            actions = actions,
            onPickAttachment = { attachmentLauncher.launch("*/*") }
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
