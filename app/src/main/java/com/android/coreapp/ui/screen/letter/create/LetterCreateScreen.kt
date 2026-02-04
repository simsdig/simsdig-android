package com.android.coreapp.ui.screen.letter.create

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.android.coreapp.ui.components.CoreErrorToast
import com.android.coreapp.ui.components.CoreSuccessToast
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterCreateScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterCreateViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    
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

    // Auto dismiss toast
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LetterCreateContent(
            uiState = uiState,
            onEvent = viewModel::onEvent
        )

        CoreSuccessToast(
            visible = toastMessage != null && !isToastError,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )

        CoreErrorToast(
            visible = toastMessage != null && isToastError,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}
