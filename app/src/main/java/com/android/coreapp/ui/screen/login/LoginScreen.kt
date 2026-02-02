package com.android.coreapp.ui.screen.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import com.android.coreapp.ui.components.CoreSuccessToast
import com.android.coreapp.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LoginScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = koinViewModel(),
    message: String? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    
    var toastMessage by remember { mutableStateOf(message) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LoginEffect.NavigateToHome -> {
                    navController.navigate("main_screen") {
                        popUpTo(Screen.Login.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                is LoginEffect.ShowError -> {
                    // Toast or Snackbar could be shown here if needed via global scaffold state
                }
            }
        }
    }

    // Auto dismiss toast
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }

    // Fallback: If state says logged in (e.g. from previous session or rapid state update), navigate.
    LaunchedEffect(uiState.isLoggedIn) {
        if (uiState.isLoggedIn) {
             navController.navigate("main_screen") {
                popUpTo(Screen.Login.route) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LoginContent(
            uiState = uiState,
            onEvent = viewModel::onEvent
        )
        
        CoreSuccessToast(
            visible = toastMessage != null,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}