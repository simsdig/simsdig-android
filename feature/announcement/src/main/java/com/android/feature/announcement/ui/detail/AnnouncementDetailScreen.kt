package com.android.feature.announcement.ui.detail

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

/**
 * Stateful detail screen: owns the ViewModel, collects state, and maps one-off effects to
 * navigation/toast. Registered on the outer graph by [com.android.feature.announcement.navigation.announcementNavGraph].
 */
@Composable
fun AnnouncementDetailScreen(
    navController: NavController,
    slug: String,
    modifier: Modifier = Modifier,
    viewModel: AnnouncementDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(slug) {
        viewModel.load(slug)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AnnouncementDetailEffect.NavigateBack -> navController.popBackStack()
                is AnnouncementDetailEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    AnnouncementDetailContent(
        uiState = uiState,
        onBack = viewModel::navigateBack,
        modifier = modifier
    )
}
