package com.android.coreapp.ui.screen.announcement.list

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.android.coreapp.ui.navigation.Screen
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AnnouncementListScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: AnnouncementListViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AnnouncementListEffect.NavigateToDetail -> {
                    navController.navigate(Screen.AnnouncementDetail.createRoute(effect.id))
                }
                is AnnouncementListEffect.ShowToast -> {
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    AnnouncementListContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier
    )
}