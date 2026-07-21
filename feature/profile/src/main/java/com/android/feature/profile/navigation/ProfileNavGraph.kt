package com.android.feature.profile.navigation

import android.webkit.CookieManager
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.profile.ui.changepassword.ChangePasswordScreen
import com.android.feature.profile.ui.edit.EditProfileScreen
import com.android.feature.profile.ui.legal.LegalScreen
import com.android.feature.profile.ui.legal.ProfileLegalTexts
import com.android.feature.profile.ui.main.ProfileContent
import com.android.feature.profile.ui.main.ProfileEffect
import com.android.feature.profile.ui.main.ProfileViewModel
import com.android.feature.profile.ui.settings.SettingsScreen
import com.android.feature.profile.ui.settings.SettingsViewModel
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel
import kotlin.coroutines.resume

/**
 * Bottom-tab root for the "Profil" tab. Hosted by :app inside the nested tab NavHost and handed the
 * OUTER rootNavController so taps push the full-screen profile routes registered by [profileNavGraph]
 * as well as the :app-owned attendance-history / letter-list / login destinations.
 */
@Composable
fun ProfileTabRoute(
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    val viewModel: ProfileViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ProfileEffect.NavigateToAttendanceHistory ->
                    navController.navigate(ProfileRoutes.EXTERNAL_ATTENDANCE_HISTORY) { launchSingleTop = true }

                is ProfileEffect.NavigateToEditProfile ->
                    navController.navigate(ProfileRoutes.EDIT)

                is ProfileEffect.NavigateToPrivacyPolicy ->
                    navController.navigate(ProfileRoutes.PRIVACY_POLICY)

                is ProfileEffect.NavigateToTermsConditions ->
                    navController.navigate(ProfileRoutes.TERMS_CONDITIONS)

                is ProfileEffect.NavigateToSettings ->
                    navController.navigate(ProfileRoutes.SETTINGS) { launchSingleTop = true }

                is ProfileEffect.NavigateToChangePassword ->
                    navController.navigate(ProfileRoutes.CHANGE_PASSWORD) { launchSingleTop = true }

                is ProfileEffect.NavigateToLetterList ->
                    navController.navigate(ProfileRoutes.EXTERNAL_LETTER_LIST) { launchSingleTop = true }

                is ProfileEffect.NavigateToLogin -> {
                    clearSessionCookies()
                    navController.navigate(ProfileRoutes.EXTERNAL_SCHOOL_SELECTION) {
                        popUpTo(0) { inclusive = true }
                    }
                }

                is ProfileEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Refresh cached identity every time the tab is shown (parity with the legacy ProfileScreen).
    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    ProfileContent(
        uiState = uiState,
        onRefresh = viewModel::refresh,
        onSettingsClick = viewModel::onSettingsClick,
        onEditProfileClick = viewModel::onEditProfileClick,
        onAttendanceHistoryClick = viewModel::onAttendanceHistoryClick,
        onLetterListClick = viewModel::onLetterListClick,
        onChangePasswordClick = viewModel::onChangePasswordClick,
        onNotificationClick = viewModel::onNotificationClick,
        onPrivacyPolicyClick = viewModel::onPrivacyPolicyClick,
        onTermsConditionsClick = viewModel::onTermsConditionsClick,
        onLogoutClick = viewModel::onLogoutClick,
        onConfirmLogout = viewModel::onConfirmLogout,
        onDismissLogoutDialog = viewModel::onDismissLogoutDialog,
        modifier = modifier,
    )
}

/**
 * Registers the profile full-screen destinations on :app's OUTER NavHost: edit-profile form and the
 * two legal (privacy / terms) drill-downs. Route strings are unchanged from the legacy :app graph.
 */
fun NavGraphBuilder.profileNavGraph(navController: NavController) {
    composable(route = ProfileRoutes.EDIT) {
        EditProfileScreen(navController = navController)
    }

    composable(route = ProfileRoutes.CHANGE_PASSWORD) {
        ChangePasswordScreen(navController = navController)
    }

    composable(route = ProfileRoutes.PRIVACY_POLICY) {
        LegalScreen(
            title = ProfileLegalTexts.PRIVACY_TITLE,
            content = ProfileLegalTexts.PRIVACY_POLICY,
            navController = navController
        )
    }

    composable(route = ProfileRoutes.TERMS_CONDITIONS) {
        LegalScreen(
            title = ProfileLegalTexts.TERMS_TITLE,
            content = ProfileLegalTexts.TERMS_CONDITIONS,
            navController = navController
        )
    }

    composable(route = ProfileRoutes.SETTINGS) {
        val settingsViewModel: SettingsViewModel = koinViewModel()
        val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()

        SettingsScreen(
            themeMode = themeMode,
            onThemeSelected = settingsViewModel::setThemeMode,
            onBackClick = { navController.popBackStack() }
        )
    }
}

/**
 * Clears WebView session cookies on logout. Inlined here (mirrors :app's LoginWebView helper) so the
 * feature carries no dependency on :app; the login flow's own copy is untouched.
 */
private suspend fun clearSessionCookies() {
    kotlinx.coroutines.withTimeoutOrNull(3000) {
        kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies {
                cookieManager.flush()
                if (continuation.isActive) {
                    continuation.resume(Unit)
                }
            }
        }
    }
}
