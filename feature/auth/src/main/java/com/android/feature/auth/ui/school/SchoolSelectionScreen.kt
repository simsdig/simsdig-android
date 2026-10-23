package com.android.feature.auth.ui.school

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.android.core.designsystem.theme.SurfaceContainerLow
import com.android.feature.auth.navigation.AuthRoutes
import com.android.feature.auth.oauth.rememberCustomTabsLauncher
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
    // Resolved in the theme: the Custom Tab toolbar is painted by the browser from an ARGB int.
    val browserToolbarColor = SurfaceContainerLow.toArgb()
    // Bound while shown so the tab opens with a session (SG-222).
    val signInBrowser = rememberCustomTabsLauncher()

    LaunchedEffect(message) {
        message?.let(viewModel::showArrivalMessage)
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is SchoolSelectionEffect.NavigateToHome -> {
                    navController.navigate(AuthRoutes.HOME) {
                        popUpTo(AuthRoutes.SCHOOL_SELECTION) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                is SchoolSelectionEffect.OpenSignInPage -> {
                    if (signInBrowser.open(context, effect.url, browserToolbarColor)) {
                        viewModel.onSignInPageOpened()
                    } else {
                        viewModel.showError("Tidak ada browser untuk membuka halaman masuk")
                    }
                }
            }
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

    SchoolSelectionContent(
        uiState = uiState,
        onOpenSchoolList = viewModel::openSchoolList,
        onCloseSchoolList = viewModel::closeSchoolList,
        onSchoolSelected = viewModel::selectSchool,
        onSearchQueryChanged = viewModel::updateSearchQuery,
        onSignInClick = viewModel::signIn,
        onRetryLoadSchools = viewModel::retryLoadSchools,
        modifier = modifier.fillMaxSize()
    )
}
