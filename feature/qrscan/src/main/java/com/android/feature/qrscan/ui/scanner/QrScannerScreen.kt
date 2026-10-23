package com.android.feature.qrscan.ui.scanner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.koin.androidx.compose.koinViewModel

@Composable
fun QrScannerScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: QrScannerViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    QrScannerContent(
        uiState = uiState,
        onQrCodeDetected = viewModel::onQrCodeDetected,
        onToggleTorch = viewModel::toggleTorch,
        onDismissOutcome = viewModel::dismissOutcome,
        onBack = { navController.popBackStack() },
        modifier = modifier,
    )
}
