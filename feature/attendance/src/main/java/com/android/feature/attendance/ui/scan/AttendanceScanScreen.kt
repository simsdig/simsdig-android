package com.android.feature.attendance.ui.scan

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
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.SuccessToast
import com.android.core.designsystem.components.toast.ToastType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AttendanceScanScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceScanViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastType by remember { mutableStateOf(ToastType.INFO) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AttendanceScanEffect.NavigateBack -> navController.popBackStack()
                is AttendanceScanEffect.ShowToast -> {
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

    Box(modifier = modifier) {
        AttendanceScanContent(
            uiState = uiState,
            onQrCodeDetected = viewModel::onQrCodeScanned,
            onToggleTorch = viewModel::onToggleTorch,
            onBackClick = { navController.popBackStack() }
        )

        SuccessToast(
            visible = toastMessage != null && toastType == ToastType.SUCCESS,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
        )

        ErrorToast(
            visible = toastMessage != null && toastType == ToastType.ERROR,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
        )
    }
}
