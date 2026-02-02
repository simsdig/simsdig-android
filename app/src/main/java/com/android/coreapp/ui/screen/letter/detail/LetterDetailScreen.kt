package com.android.coreapp.ui.screen.letter.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterDetailScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(key1 = Unit) {
        val letterId = navController.currentBackStackEntry?.arguments?.getString("letterId")
        if (letterId != null) {
            viewModel.onEvent(LetterDetailEvent.LoadDetail(letterId))
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LetterDetailEffect.NavigateBack -> {
                    navController.popBackStack()
                }
                is LetterDetailEffect.ShowToast -> {
                    // Show toast - Ideally integrate with a Toast component here
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LetterDetailContent(
            uiState = uiState,
            onEvent = viewModel::onEvent
        )
    }
}