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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.android.feature.auth.navigation.AuthRoutes
import com.android.core.designsystem.components.toast.CustomToast
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.auth.oauth.CustomTabsLauncher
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
    val context = LocalContext.current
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
                // The browser takes over from here. Failing to open one is the only outcome worth
                // saying anything about: a device without a Custom Tabs provider still gets its
                // default browser, and one that closes the tab simply comes back to this screen.
                is SchoolSelectionEffect.OpenSignInPage -> {
                    if (!CustomTabsLauncher.open(context, effect.url)) {
                        viewModel.showError("Tidak ada browser untuk membuka halaman masuk")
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

    // Surface ViewModel errors (no school picked, a refused sign-in, a callback that failed) as a
    // toast.
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            toastMessage = it
            viewModel.clearError()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        SchoolSelectionContent(
            uiState = uiState,
            onOpenSchoolList = viewModel::openSchoolList,
            onCloseSchoolList = viewModel::closeSchoolList,
            onSchoolSelected = viewModel::selectSchool,
            onSearchQueryChanged = viewModel::updateSearchQuery,
            onSignInClick = viewModel::signIn,
            onRetryLoadSchools = viewModel::retryLoadSchools,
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
