package com.android.coreapp.ui.screen.announcement.detail

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AnnouncementDetailScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    announcementId: Int,
    viewModel: AnnouncementDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(announcementId) {
        viewModel.onEvent(AnnouncementDetailEvent.LoadDetail(announcementId))
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AnnouncementDetailEffect.NavigateBack -> {
                    navController.popBackStack()
                }
                is AnnouncementDetailEffect.ShowToast -> {
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    AnnouncementDetailContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier
    )
}