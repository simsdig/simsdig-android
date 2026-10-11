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
    // Resolved here, in the theme, because the Custom Tab's toolbar is painted by the browser from
    // an ARGB int: it has no theme of its own to read the token from.
    val browserToolbarColor = SurfaceContainerLow.toArgb()
    // Bound to the browser while this screen is shown, so the tab opens with a session (SG-222).
    val signInBrowser = rememberCustomTabsLauncher()

    // The message this screen was sent with - "Sesi telah berakhir..." from the session redirect.
    // It takes the same line under the button as every other message, and the ViewModel shows it
    // once, so a rotation does not bring it back after the user has moved on.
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
                // The browser takes over from here. Failing to open one is the only outcome worth
                // saying anything about: a device without a Custom Tabs provider still gets its
                // default browser, and one that closes the tab simply comes back to this screen.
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
