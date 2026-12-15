package com.android.feature.letter.ui.list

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
import com.android.feature.letter.navigation.LetterRoutes
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.SuccessToast
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterListScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterListViewModel = koinViewModel()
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
    var successMessage by remember { mutableStateOf<String?>(null) }

    val handedOverMessage by navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow<String?>("successMessage", null)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }

    LaunchedEffect(handedOverMessage) {
        handedOverMessage?.let {
            successMessage = it
            navController.currentBackStackEntry?.savedStateHandle?.set<String?>("successMessage", null)
        }
    }

    LaunchedEffect(successMessage) {
        if (successMessage != null) {
            delay(3000)
            successMessage = null
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LetterListEffect.NavigateBack -> {
                    navController.popBackStack()
                }
                is LetterListEffect.NavigateToCreate -> {
                    navController.navigate(LetterRoutes.CREATE) {
                        launchSingleTop = true
                    }
                }
                is LetterListEffect.NavigateToDetail -> {
                    navController.navigate(LetterRoutes.detail(effect.letterId))
                }
                is LetterListEffect.NavigateToOutgoingDetail -> {
                    navController.navigate(LetterRoutes.outgoingDetail(effect.outgoingLetterId))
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
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSelectFilter = viewModel::selectFilter,
            onToggleFilterMenu = viewModel::toggleFilterMenu,
            onRefresh = viewModel::refresh,
            onNavigateBack = viewModel::navigateBack,
            onNavigateToCreate = viewModel::navigateToCreate,
            onNavigateToDetail = viewModel::navigateToDetail,
            onSelectTab = viewModel::selectTab,
            onDocumentClick = viewModel::onDocumentClick,
            onLoadMoreDocuments = viewModel::loadMoreDocuments,
            onRetryDocuments = viewModel::retryDocuments,
            onApprovalClick = viewModel::onApprovalClick,
            onRefreshApprovals = viewModel::refreshApprovals,
            onLoadMoreApprovals = viewModel::loadMoreApprovals,
            onRetryApprovals = viewModel::retryApprovals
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

        SuccessToast(
            visible = successMessage != null,
            message = successMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}
