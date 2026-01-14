package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.android.coreapp.ui.components.CustomToast
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.ui.components.clearSessionCookies
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.components.MenuGridSection
import com.android.coreapp.ui.screen.home.components.TopBarHome
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.domain.common.Constant
import org.koin.androidx.compose.koinViewModel

data class MenuItem(
    val icon: ImageVector,
    val title: String,
    val backgroundColor: Color,
    val route: String
)

@Composable
fun HomeScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    var showToast by remember { mutableStateOf(false) }
    var showLogoutToast by remember { mutableStateOf(false) }
    var logoutSuccess by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.checkSession()
    }

    LaunchedEffect(uiState.logoutSuccess) {
        if (uiState.logoutSuccess != null) {
            logoutSuccess = uiState.logoutSuccess == true
            showLogoutToast = true
            kotlinx.coroutines.delay(3000)
            showLogoutToast = false
            kotlinx.coroutines.delay(300)
            if (uiState.logoutSuccess == true) {
                clearSessionCookies(Constant.BASE_URL)
                viewModel.onNavigatedToLogin()
                navController.navigate(Screen.Login.route) {
                    popUpTo(0) { inclusive = true }
                }
            }
            viewModel.resetLogoutState()
        }
    }

    LaunchedEffect(showToast) {
        if (showToast) {
            kotlinx.coroutines.delay(3000)
            showToast = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
//        Box(
//            modifier = Modifier
//                .fillMaxWidth()
//                .height(400.dp)
//                .background(
//                    brush = Brush.horizontalGradient(
//                        colors = listOf(GradientStart, GradientEnd)
//                    ),
//                    shape = RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp)
//                )
//        )

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            TopBarHome(
                onNotificationClick = {},
                onLogoutClick = {
                    clearSessionCookies(Constant.BASE_URL)
                    viewModel.logout()
                },
                onProfileClick = {
                    navController.navigate(Screen.Profile.route) {
                        launchSingleTop = true
                    }
                },
                userName = uiState.userName
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

//                WelcomeCard(
//                    userName = uiState.userName ?: "User",
//                    userEmail = uiState.userEmail,
//                    userPhotoUrl = uiState.userProfile
//                )
//
//                Spacer(modifier = Modifier.height(28.dp))

                MenuGridSection(
                    modifier = Modifier,
                    onMenuClick = { menuItem ->
                        navController.navigate(menuItem.route) {
                            launchSingleTop = true
                        }
                    },
                    onFeatureComingSoon = {
                        showToast = true
                    }
                )

                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            CustomToast(
                message = "Fitur Segera Hadir",
                type = ToastType.INFO,
                visible = showToast
            )

            CustomToast(
                message = if (logoutSuccess) "Berhasil Logout" else "Gagal Logout",
                type = if (logoutSuccess) ToastType.SUCCESS else ToastType.ERROR,
                visible = showLogoutToast
            )
        }
    }
}

