package com.android.coreapp.ui.screen.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.InfoToast
import com.android.core.designsystem.components.toast.SuccessToast
import com.android.core.designsystem.components.toast.ToastType
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.components.rememberHomeServices
import com.android.coreapp.ui.screen.home.whatsnew.WhatsNewDialog
import com.android.coreapp.ui.screen.notification.NotificationViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun HomeScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    tabNavController: NavController? = null,
    viewModel: HomeViewModel = koinViewModel(),
    notificationViewModel: NotificationViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val notificationState by notificationViewModel.uiState.collectAsState()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastType by remember { mutableStateOf(ToastType.INFO) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
                // The badge has to survive what the Notifikasi screen did to the inbox: that screen
                // holds its own NotificationViewModel, so this instance only learns about a row
                // read, deleted or cleared there by re-reading when Beranda is shown again.
                notificationViewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is HomeEffect.NavigateTo -> {
                    navController.navigate(effect.route) {
                        if (effect.isSingleTop) launchSingleTop = true
                    }
                }
                is HomeEffect.NavigateToTab -> {
                    // Same options the bottom bar uses, so the tab lands in the
                    // identical state whether it was reached by tap or from here.
                    tabNavController?.navigate(effect.route) {
                        popUpTo(tabNavController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
                is HomeEffect.NavigateToLogin -> {
                    val route = if (effect.message != null) {
                        "${Screen.SchoolSelection.route}?message=${effect.message}"
                    } else {
                        Screen.SchoolSelection.route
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
            // Beranda holds a NotificationViewModel only for this count; every action on the inbox
            // now belongs to the Notifikasi screen, which opens on the root controller so it covers
            // the bottom bar.
            unreadCount = notificationState.unreadCount,
            onNotificationClick = { navController.navigate(Screen.NotificationList.route) },
            services = rememberHomeServices(),
            modifier = Modifier
        )

        SuccessToast(
            visible = toastMessage != null && toastType == ToastType.SUCCESS,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )

        ErrorToast(
            visible = toastMessage != null && toastType == ToastType.ERROR,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )

        InfoToast(
            visible = toastMessage != null && (toastType == ToastType.INFO || toastType == ToastType.WARNING),
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )

        // Beranda is behind sign-in, so reaching here is already the "never before signed in"
        // rule. Nothing else on this screen opens a dialog, so there is nothing to stack on.
        uiState.whatsNew?.let { release ->
            WhatsNewDialog(
                release = release,
                onDismiss = { viewModel.onEvent(HomeEvent.DismissWhatsNew) }
            )
        }
    }
}


