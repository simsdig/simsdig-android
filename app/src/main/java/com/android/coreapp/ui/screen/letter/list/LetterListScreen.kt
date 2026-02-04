package com.android.coreapp.ui.screen.letter.list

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
import com.android.coreapp.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterListScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterListViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    
    // Observe refresh flag from navigation
    val refreshNeeded by navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow("refresh", false)
        ?.collectAsState() ?: remember { mutableStateOf(false) }

    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            viewModel.onEvent(LetterListEvent.Refresh)
            navController.currentBackStackEntry?.savedStateHandle?.set("refresh", false)
        }
    }
    
    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LetterListEffect.NavigateBack -> {
                    navController.popBackStack()
                }
                is LetterListEffect.NavigateToCreate -> {
                    navController.navigate(Screen.LetterCreate.route) {
                        launchSingleTop = true
                    }
                }
                is LetterListEffect.NavigateToDetail -> {
                    navController.navigate(Screen.LetterDetail.createRoute(
                        id = effect.letterId
                    ))
                }
                is LetterListEffect.ShowToast -> {
                    toastMessage = effect.message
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

    Box(modifier = modifier.fillMaxSize()) {
        LetterListContent(
            uiState = uiState,
            onEvent = viewModel::onEvent
        )

        if (toastMessage != null) {
            CoreErrorToast(
                visible = true,
                message = toastMessage ?: "",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 80.dp)
            )
        }
    }
}
