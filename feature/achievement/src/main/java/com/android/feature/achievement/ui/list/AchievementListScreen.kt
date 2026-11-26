package com.android.feature.achievement.ui.list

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
import com.android.feature.achievement.navigation.AchievementRoutes
import com.android.core.designsystem.components.toast.ErrorToast
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AchievementListScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AchievementListViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val refreshNeeded by navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow("refresh", false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            viewModel.refresh()
            navController.currentBackStackEntry?.savedStateHandle?.set("refresh", false)
        }
    }

    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AchievementListEffect.NavigateBack -> navController.popBackStack()
                is AchievementListEffect.NavigateToCreate -> {
                    navController.navigate(AchievementRoutes.CREATE) {
                        launchSingleTop = true
                    }
                }
                is AchievementListEffect.NavigateToDetail -> {
                    navController.navigate(AchievementRoutes.detail(effect.achievementId)) {
                        launchSingleTop = true
                    }
                }
                is AchievementListEffect.ShowToast -> {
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
        AchievementListContent(
            uiState = uiState,
            onSelectFilter = viewModel::selectFilter,
            onSelectStatus = viewModel::selectStatus,
            onRefresh = viewModel::refresh,
            onNavigateBack = viewModel::navigateBack,
            onNavigateToCreate = viewModel::navigateToCreate,
            onOpenAchievement = viewModel::openAchievement
        )

        if (toastMessage != null) {
            ErrorToast(
                visible = true,
                message = toastMessage ?: "",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 80.dp)
            )
        }
    }
}
