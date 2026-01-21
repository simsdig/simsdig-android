package com.android.coreapp.ui.screen.profile.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.android.coreapp.ui.navigation.Screen
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ProfileScreen(
    navController: NavController,
    viewModel: ProfileViewModel = koinViewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ProfileEffect.NavigateToEditProfile -> {
                    navController.navigate(Screen.EditProfile.route)
                }
                is ProfileEffect.NavigateToLetterList -> {
                    navController.navigate(Screen.LetterList.route) {
                        launchSingleTop = true
                    }
                }
                is ProfileEffect.ShowToast -> {

                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onEvent(ProfileEvent.Refresh)
    }

    ProfileContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier
    )
}
