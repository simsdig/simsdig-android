package com.android.feature.auth.ui.login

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
import com.android.feature.auth.navigation.AuthRoutes
import com.android.core.designsystem.components.toast.SuccessToast
import com.android.feature.auth.ui.login.google.rememberGoogleSignInAction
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
                    navController.navigate(AuthRoutes.HOME) {
                        popUpTo(AuthRoutes.LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                is LoginEffect.ShowError -> {
                    toastMessage = effect.message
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

    LaunchedEffect(uiState.isLoggedIn) {
        if (uiState.isLoggedIn) {
             navController.navigate(AuthRoutes.HOME) {
                popUpTo(AuthRoutes.LOGIN) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val onGoogleSignInClick = rememberGoogleSignInAction(
        onIdToken = viewModel::onGoogleIdTokenReceived,
        onError = viewModel::showError
    )

    Box(modifier = modifier.fillMaxSize()) {
        LoginContent(
            uiState = uiState,
            onTokenReceived = viewModel::onTokenReceived,
            onGoogleSignInClick = onGoogleSignInClick,
            modifier = Modifier.fillMaxSize()
        )

        SuccessToast(
            visible = toastMessage != null,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}
