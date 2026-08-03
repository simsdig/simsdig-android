package com.android.feature.qrscan.ui.scanner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.koin.androidx.compose.koinViewModel

/**
 * Stateful entry point for the generic Core QR scanner.
 *
 * Everything the screen does is state-driven (there is no one-off effect to route), so it collects
 * the state, forwards the intents and owns the single navigation decision: leaving.
 */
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
