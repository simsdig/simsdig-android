package com.android.feature.auth.ui.school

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
import com.android.core.designsystem.components.toast.CustomToast
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.auth.ui.login.google.rememberGoogleSignInAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun SchoolSelectionScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: SchoolSelectionViewModel = koinViewModel(),
    message: String? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var toastMessage by remember { mutableStateOf(message) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is SchoolSelectionEffect.NavigateToHome -> {
                    navController.navigate(AuthRoutes.HOME) {
                        popUpTo(AuthRoutes.SCHOOL_SELECTION) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                is SchoolSelectionEffect.ShowError -> {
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
                popUpTo(AuthRoutes.SCHOOL_SELECTION) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    // Surface ViewModel errors (Google account not linked, no school picked, etc.) as a toast.
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            toastMessage = it
            viewModel.clearError()
        }
    }

    val googleSignIn = rememberGoogleSignInAction(
        onIdToken = viewModel::onGoogleIdTokenReceived,
        onError = viewModel::showError
    )
    // Keep the button tappable and guide the user instead of showing a dead, disabled button.
    val onGoogleSignInClick: () -> Unit = {
        if (uiState.selectedSchool == null) {
            viewModel.showError("Pilih sekolah dulu untuk masuk dengan Google")
        } else {
            googleSignIn()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        SchoolSelectionContent(
            uiState = uiState,
            onOpenSchoolList = viewModel::openSchoolList,
            onCloseSchoolList = viewModel::closeSchoolList,
            onSchoolSelected = viewModel::selectSchool,
            onSearchQueryChanged = viewModel::updateSearchQuery,
            onContinueClicked = viewModel::onContinueClicked,
            onLoginDismissed = viewModel::dismissLogin,
            onTokenReceived = viewModel::onTokenReceived,
            onGoogleSignInClick = onGoogleSignInClick,
            modifier = Modifier.fillMaxSize()
        )

        CustomToast(
            visible = toastMessage != null,
            message = toastMessage ?: "",
            type = ToastType.WARNING,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}
