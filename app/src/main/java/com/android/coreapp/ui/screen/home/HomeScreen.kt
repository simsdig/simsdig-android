package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.android.coreapp.ui.components.CustomToast
import com.android.coreapp.ui.components.MenuItemCard
import com.android.coreapp.ui.components.ProfileAvatar
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.ui.components.TopBar
import com.android.coreapp.ui.components.clearSessionCookies
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.components.MenuGridSection
import com.android.coreapp.ui.screen.home.components.WelcomeCard
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.GradientStart
import com.android.coreapp.ui.theme.GradientEnd
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.Warning
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Info
import com.android.domain.common.Constant
import org.koin.androidx.compose.koinViewModel

data class MenuItem(
    val icon: ImageVector,
    val title: String,
    val backgroundColor: Color,
    val route: String
)

@OptIn(ExperimentalMaterial3Api::class)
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
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(GradientStart, GradientEnd)
                    ),
                    shape = RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp)
                )
        )

        Scaffold(
            topBar = {
                TopBar(
                    onNotificationClick = {},
                    onLogoutClick = {
                        clearSessionCookies(Constant.BASE_URL)
                        viewModel.logout()
                    },
                    onProfileClick = {
                        navController.navigate(Screen.Profile.route) {
                            launchSingleTop = true
                        }
                    }
                )
            },
            containerColor = Color.Transparent
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues = paddingValues)
                    .verticalScroll(scrollState)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                WelcomeCard(
                    userName = uiState.userName ?: "User",
                    userEmail = uiState.userEmail,
                    userPhotoUrl = uiState.userProfile
                )

                Spacer(modifier = Modifier.height(28.dp))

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
                visible = showToast,
                padding = PaddingValues(horizontal = 16.dp, vertical = 48.dp)
            )

            CustomToast(
                message = if (logoutSuccess) "Berhasil Logout" else "Gagal Logout",
                type = if (logoutSuccess) ToastType.SUCCESS else ToastType.ERROR,
                visible = showLogoutToast,
                padding = PaddingValues(horizontal = 16.dp, vertical = 48.dp)
            )
        }
    }
}

