package com.android.feature.profile.ui.security

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.profile.navigation.ProfileRoutes
import com.android.feature.profile.ui.components.openSchoolWebPage
import org.koin.androidx.compose.koinViewModel

@Composable
fun AccountSecurityScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AccountSecurityViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // The overlay says an action is running; Back waits for it rather than leaving it half-done.
    BackHandler(enabled = uiState.isWorking) {}

    // The first open and every return from the browser: what was added there shows only on a re-read.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AccountSecurityEffect.OpenWebPage ->
                    if (!context.openSchoolWebPage(effect.url)) {
                        ToastManager.showToast("Tidak ada browser untuk membuka halaman ini", ToastType.ERROR)
                    }

                AccountSecurityEffect.NavigateToLoginHistory ->
                    navController.navigate(ProfileRoutes.LOGIN_HISTORY) { launchSingleTop = true }

                AccountSecurityEffect.NavigateToLogin ->
                    navController.navigate(ProfileRoutes.EXTERNAL_SCHOOL_SELECTION) {
                        popUpTo(0) { inclusive = true }
                    }

                is AccountSecurityEffect.ShowToast ->
                    ToastManager.showToast(effect.message, if (effect.isError) ToastType.ERROR else ToastType.SUCCESS)
            }
        }
    }

    val actions = remember(viewModel, navController) {
        AccountSecurityActions(
            onBack = { navController.popBackStack() },
            onRefresh = viewModel::onRefresh,
            onRetry = viewModel::onRetry,
            onRevokeSession = viewModel::onRevokeSessionClick,
            onRevokeOthers = viewModel::onRevokeOthersClick,
            onAddPasskey = viewModel::onAddPasskeyClick,
            onRenamePasskey = viewModel::onRenamePasskeyClick,
            onDeletePasskey = viewModel::onDeletePasskeyClick,
            onLinkedAccounts = viewModel::onLinkedAccountsClick,
            onLoginHistory = viewModel::onLoginHistoryClick,
            onRenameValueChange = viewModel::onRenameValueChange,
            onConfirmRevokeSession = viewModel::onConfirmRevokeSession,
            onConfirmRevokeOthers = viewModel::onConfirmRevokeOthers,
            onConfirmRename = viewModel::onConfirmRename,
            onConfirmDeletePasskey = viewModel::onConfirmDeletePasskey,
            onDismissDialog = viewModel::dismissDialog,
        )
    }

    AccountSecurityContent(uiState = uiState, actions = actions, modifier = modifier)
}
