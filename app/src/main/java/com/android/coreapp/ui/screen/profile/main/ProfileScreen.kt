package com.android.coreapp.ui.screen.profile.main

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavController
import com.android.coreapp.ui.components.LoadingOverlay
import com.android.coreapp.ui.components.clearSessionCookies
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Primary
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
                is ProfileEffect.NavigateToAttendanceHistory -> {
                    navController.navigate(Screen.AttendanceHistory.route) {
                        launchSingleTop = true
                    }
                }
                is ProfileEffect.NavigateToEditProfile -> {
                    navController.navigate(Screen.EditProfile.route)
                }
                is ProfileEffect.NavigateToPrivacyPolicy -> {
                    navController.navigate(Screen.PrivacyPolicy.route)
                }
                is ProfileEffect.NavigateToTermsConditions -> {
                    navController.navigate(Screen.TermsConditions.route)
                }
                is ProfileEffect.NavigateToLetterList -> {
                    navController.navigate(Screen.LetterList.route) {
                        launchSingleTop = true
                    }
                }
                is ProfileEffect.NavigateToLogin -> {
                    clearSessionCookies()
                    navController.navigate(Screen.SchoolSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
                is ProfileEffect.ShowToast -> {
                    // Handle toast if needed
                }

                else -> {}
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onEvent(ProfileEvent.Refresh)
    }

    if (uiState.showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(ProfileEvent.OnDismissLogoutDialog) },
            containerColor = com.android.coreapp.ui.theme.BackgroundPaperLight,
            title = {
                Text(
                    text = "Konfirmasi Keluar",
                    fontFamily = CustomFontFamily,
                    color = com.android.coreapp.ui.theme.TextPrimaryLight
                )
            },
            text = {
                Text(
                    text = "Apakah Anda yakin ingin keluar dari akun ini?",
                    fontFamily = CustomFontFamily,
                    color = com.android.coreapp.ui.theme.TextSecondaryLight
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.onEvent(ProfileEvent.OnConfirmLogout) }) {
                    Text(
                        text = "Keluar",
                        color = Error,
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.onEvent(ProfileEvent.OnDismissLogoutDialog) }) {
                    Text(
                        text = "Batal",
                        color = Primary,
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )
    }

    ProfileContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier
    )

    LoadingOverlay(
        isLoading = uiState.isLoggingOut,
        message = "Sedang keluar..."
    )
}
