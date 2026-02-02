package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.android.coreapp.ui.components.CoreErrorToast
import com.android.coreapp.ui.components.CoreInfoToast
import com.android.coreapp.ui.components.CoreSuccessToast
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.ui.components.clearSessionCookies
import com.android.coreapp.ui.navigation.Screen
import com.android.domain.common.Constant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun HomeScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastType by remember { mutableStateOf(ToastType.INFO) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is HomeEffect.NavigateTo -> {
                    navController.navigate(effect.route) {
                        if (effect.isSingleTop) launchSingleTop = true
                    }
                }
                is HomeEffect.NavigateToLogin -> {
                    clearSessionCookies(Constant.BASE_URL)

                    val route = if (effect.message != null) {
                        "${Screen.Login.route}?message=${effect.message}"
                    } else {
                        Screen.Login.route
                    }

                    navController.navigate(route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
                is HomeEffect.ShowToast -> {
                    toastMessage = effect.message
                    toastType = effect.type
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

    LaunchedEffect(Unit) {
        viewModel.onEvent(HomeEvent.LoadUserData)
    }

    Box(modifier = modifier) {
        HomeContent(
            uiState = uiState,
            onEvent = viewModel::onEvent,
            modifier = Modifier
        )

        CoreSuccessToast(
            visible = toastMessage != null && toastType == ToastType.SUCCESS,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )

        CoreErrorToast(
            visible = toastMessage != null && toastType == ToastType.ERROR,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )

        CoreInfoToast(
            visible = toastMessage != null && (toastType == ToastType.INFO || toastType == ToastType.WARNING),
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}


