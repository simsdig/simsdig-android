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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.android.coreapp.ui.components.CustomToast
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.ui.screen.home.components.MenuGridSection
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import org.koin.androidx.compose.koinViewModel

data class MenuItem(
    val icon: Int,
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
    val scrollState = rememberScrollState()
    var showToast by remember { mutableStateOf(false) }
    var showLogoutToast by remember { mutableStateOf(false) }
    var logoutMessage by remember { mutableStateOf("") }
    var logoutToastType by remember { mutableStateOf(ToastType.SUCCESS) }

    LaunchedEffect(Unit) {
        viewModel.checkSession()
    }

    LaunchedEffect(showToast) {
        if (showToast) {
            kotlinx.coroutines.delay(3000)
            showToast = false
        }
    }

    LaunchedEffect(showLogoutToast) {
        if (showLogoutToast) {
            kotlinx.coroutines.delay(3000)
            showLogoutToast = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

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
                message = logoutMessage,
                type = logoutToastType,
                visible = showLogoutToast
            )
        }
    }
}

