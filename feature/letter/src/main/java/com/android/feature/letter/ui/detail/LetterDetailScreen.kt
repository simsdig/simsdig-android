package com.android.feature.letter.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.letter.navigation.LetterRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterDetailScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(key1 = Unit) {
        val letterId = navController.currentBackStackEntry?.arguments?.getString("letterId")
        if (letterId != null) {
            viewModel.loadDetail(letterId)
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LetterDetailEffect.NavigateBack -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set("refresh", true)
                    navController.popBackStack()
                }
                is LetterDetailEffect.ShowToast -> {}
                is LetterDetailEffect.NavigateToRevise -> {
                    navController.navigate(LetterRoutes.revise(effect.id))
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LetterDetailContent(
            uiState = uiState,
            onRefresh = viewModel::refresh,
            onNavigateBack = viewModel::navigateBack,
            onNavigateToRevise = viewModel::navigateToRevise
        )
    }
}
