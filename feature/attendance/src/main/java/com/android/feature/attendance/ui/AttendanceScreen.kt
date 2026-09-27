package com.android.feature.attendance.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.attendance.navigation.AttendanceRoutes
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.InfoToast
import com.android.feature.attendance.ui.components.LoadingOverlay
import com.android.core.designsystem.components.toast.SuccessToast
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.ui.components.permission.LocationPermissionHandler
import com.android.feature.attendance.ui.components.LateWarningDialog
import com.android.feature.attendance.ui.components.MockLocationWarningDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AttendanceScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = remember(viewModel) { AttendanceActions.from(viewModel) }

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastType by remember { mutableStateOf(ToastType.INFO) }
    var lateWarningMinutes by remember { mutableStateOf<Int?>(null) }

    // The submission screen flags a filed or cancelled status, which changes today's record.
    val refreshNeeded by navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow(AttendanceRoutes.REFRESH_KEY, false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            viewModel.refresh()
            navController.currentBackStackEntry?.savedStateHandle?.set(AttendanceRoutes.REFRESH_KEY, false)
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AttendanceEffect.NavigateBack -> {
                    navController.popBackStack()
                }
                is AttendanceEffect.ShowToast -> {
                    toastMessage = effect.message
                    toastType = effect.type
                }
                is AttendanceEffect.ShowLateWarningDialog -> {
                    lateWarningMinutes = effect.lateMinutes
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

    LocationPermissionHandler(
        onPermissionResult = { granted ->
            if (granted) {
                viewModel.onLocationPermissionGranted()
            } else {
                viewModel.onLocationPermissionDenied()
            }
        },
        navController = navController,
    ) {
        Box(modifier = modifier) {
            if (!uiState.isInitialLoading) {
                AttendanceContent(
                    uiState = uiState,
                    actions = actions,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToHistory = {
                        navController.navigate(AttendanceRoutes.HISTORY) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSubmission = {
                        navController.navigate(AttendanceRoutes.SUBMISSION) {
                            launchSingleTop = true
                        }
                    },
                    modifier = Modifier
                )
            }

            LoadingOverlay(
                isLoading = uiState.isInitialLoading,
                message = "Memuat data presensi..."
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

            // Late Warning Dialog
            lateWarningMinutes?.let { minutes ->
                LateWarningDialog(
                    lateMinutes = minutes,
                    onDismiss = { lateWarningMinutes = null }
                )
            }

            if (uiState.showMockLocationDialog) {
                MockLocationWarningDialog(
                    message = uiState.locationErrorMessage
                        ?: "Fake GPS terdeteksi. Nonaktifkan aplikasi lokasi palsu lalu coba lagi.",
                    onRetry = { viewModel.retryLocation() },
                    onBack = {
                        viewModel.dismissMockLocationDialog()
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}
