package com.android.feature.jadwal.ui.jadwal

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun JadwalScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: JadwalViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is JadwalEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    JadwalContent(
        uiState = uiState,
        onDaySelected = viewModel::onDaySelected,
        onClassSelected = viewModel::onClassSelected,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::refresh,
        onBack = { navController.popBackStack() },
        modifier = modifier,
    )
}
